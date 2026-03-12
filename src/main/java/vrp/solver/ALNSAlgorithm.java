package vrp.solver;

import vrp.model.Node;
import vrp.model.VrpData;

import java.util.*;

public class ALNSAlgorithm {

    private VrpData data;
    private Random rand = new Random();

    // 1. ALNS 核心控制参数
    private int maxIterations = 10000;
    private int segmentSize = 100;
    private double r = 0.3;
    private double xi = 0.4;
    private double tempPsi = 0.00072;
    private double coolingRate = 0.99975;

    private double phiTravel = 9.0;
    private double psiDemand = 2.0;
    private double pSimilarity = 6.0;
    private double pWorst = 3.0;

    private double[] wDestroy = {1.0, 1.0, 1.0};
    private double[] wRepair = {1.0, 1.0};
    private double[] scoreDestroy = {0, 0, 0};
    private double[] scoreRepair = {0, 0};
    private int[] countDestroy = {0, 0, 0};
    private int[] countRepair = {0, 0};

    public class Route {
        public List<Node> nodes = new ArrayList<>();
        public double currentLoad = 0.0;
        public double totalDistance = 0.0;

        public Route cloneRoute() {
            Route r = new Route();
            r.nodes.addAll(this.nodes);
            r.currentLoad = this.currentLoad;
            r.totalDistance = this.totalDistance;
            return r;
        }

        public void updateDistanceAndLoad() {
            totalDistance = 0.0;
            currentLoad = 0.0;
            if (nodes.isEmpty()) return;
            totalDistance += data.depot.distanceTo(nodes.get(0));
            currentLoad += nodes.get(0).demand;
            for (int i = 0; i < nodes.size() - 1; i++) {
                totalDistance += nodes.get(i).distanceTo(nodes.get(i + 1));
                currentLoad += nodes.get(i + 1).demand;
            }
            totalDistance += nodes.get(nodes.size() - 1).distanceTo(data.depot);
        }
    }

    public class Solution {
        public List<Route> routes = new ArrayList<>();
        public double cost = 0.0;

        public Solution cloneSolution() {
            Solution sol = new Solution();
            for (Route r : this.routes) sol.routes.add(r.cloneRoute());
            sol.cost = this.cost;
            return sol;
        }

        public void evaluate() {
            cost = 0.0;
            for (Route r : routes) {
                r.updateDistanceAndLoad();
                cost += r.totalDistance;
            }
        }
    }

    public ALNSAlgorithm(VrpData data) {
        this.data = data;
    }

    // ==========================================
    // 主求解流程
    // ==========================================
    public Solution solve() {
        Solution currentSol = generateInitialSolution();
        if (currentSol == null) return null; // 初始解生成失败直接退出

        Solution bestSol = currentSol.cloneSolution();
        double T = tempPsi * currentSol.cost;

        for (int iter = 1; iter <= maxIterations; iter++) {
            Solution newSol = currentSol.cloneSolution();
            List<Node> pool = new ArrayList<>();

            int maxNum = (int) (xi * (data.numNodes - 1));
            int upperLimit = Math.min(100, maxNum);
            int q = Math.max(4, rand.nextInt(upperLimit - 3) + 4);

            int dIdx = selectOperator(wDestroy);
            int rIdx = selectOperator(wRepair);
            countDestroy[dIdx]++;
            countRepair[rIdx]++;

            // 1. 执行破坏
            if (dIdx == 0) destroySimilarity(newSol, pool, q);
            else if (dIdx == 1) destroyRandom(newSol, pool, q);
            else destroyWorst(newSol, pool, q);

            // 【核心修复：卸货刷新】必须重新计算路线的载重，否则后续修复算子会因为“假满载”而全部拒绝插入
            for (Route r : newSol.routes) {
                r.updateDistanceAndLoad();
            }

            // 2. 执行修复
            if (rIdx == 0) repairGreedy(newSol, pool);
            else repairRegret(newSol, pool);

            // 3. 可行性防御
            if (!pool.isEmpty()) {
                T *= coolingRate;
                if (iter % segmentSize == 0) {
                    updateWeights(wDestroy, scoreDestroy, countDestroy);
                    updateWeights(wRepair, scoreRepair, countRepair);
                }
                continue; // 存在未插回的顾客，退回破坏前
            }

            newSol.evaluate();

            // 4. 打分与退火
            int score = 0;
            if (newSol.cost < bestSol.cost) {
                bestSol = newSol.cloneSolution();
                currentSol = newSol.cloneSolution();
                score = 33;
            } else if (newSol.cost < currentSol.cost) {
                currentSol = newSol.cloneSolution();
                score = 9;
            } else {
                double p = rand.nextDouble();
                if (p <= Math.exp((currentSol.cost - newSol.cost) / T)) {
                    currentSol = newSol.cloneSolution();
                    score = 13;
                }
            }

            scoreDestroy[dIdx] += score;
            scoreRepair[rIdx] += score;
            T *= coolingRate;

            if (iter % segmentSize == 0) {
                updateWeights(wDestroy, scoreDestroy, countDestroy);
                updateWeights(wRepair, scoreRepair, countRepair);
            }
            /*if (iter % (maxIterations / 100) == 0) {
                System.out.printf("ALNS Iteration %d, Best Cost: %.2f%n", iter, bestSol.cost);
            }*/
        }
        return bestSol;
    }

    private void updateWeights(double[] weights, double[] scores, int[] counts) {
        for (int i = 0; i < weights.length; i++) {
            if (counts[i] > 0) weights[i] = weights[i] * (1.0 - r) + r * (scores[i] / counts[i]);
            scores[i] = 0;
            counts[i] = 0;
        }
    }

    private int selectOperator(double[] weights) {
        double sum = Arrays.stream(weights).sum();
        double target = rand.nextDouble() * sum;
        double current = 0;
        for (int i = 0; i < weights.length; i++) {
            current += weights[i];
            if (target <= current) return i;
        }
        return weights.length - 1;
    }

    // ==========================================
    // 破坏算子
    // ==========================================
    private void destroyRandom(Solution sol, List<Node> pool, int q) {
        List<Node> allAssigned = new ArrayList<>();
        for (Route rt : sol.routes) allAssigned.addAll(rt.nodes);
        Collections.shuffle(allAssigned, rand);

        for (int i = 0; i < q && i < allAssigned.size(); i++) {
            Node target = allAssigned.get(i);
            pool.add(target);
            for (Route rt : sol.routes) rt.nodes.remove(target);
        }
    }

    private void destroySimilarity(Solution sol, List<Node> pool, int q) {
        List<Node> allAssigned = new ArrayList<>();
        for (Route rt : sol.routes) allAssigned.addAll(rt.nodes);
        if (allAssigned.isEmpty()) return;

        Node first = allAssigned.get(rand.nextInt(allAssigned.size()));
        pool.add(first);
        allAssigned.remove(first);

        while (pool.size() < q && !allAssigned.isEmpty()) {
            Node selectedI = pool.get(rand.nextInt(pool.size()));
            allAssigned.sort(Comparator.comparingDouble(j ->
                    phiTravel * selectedI.distanceTo(j) + psiDemand * Math.abs(selectedI.demand - j.demand)
            ));

            double y = rand.nextDouble();
            int index = (int) (Math.pow(y, pSimilarity) * allAssigned.size());
            if (index >= allAssigned.size()) index = allAssigned.size() - 1;

            pool.add(allAssigned.get(index));
            allAssigned.remove(index);
        }

        for (Node n : pool) {
            for (Route rt : sol.routes) rt.nodes.remove(n);
        }
    }

    private void destroyWorst(Solution sol, List<Node> pool, int q) {
        class NodeCost {
            Node node; Route route; double costRemoved;
            NodeCost(Node n, Route r, double c) { this.node = n; this.route = r; this.costRemoved = c; }
        }

        List<NodeCost> L = new ArrayList<>();
        for (Route rt : sol.routes) {
            for (int i = 0; i < rt.nodes.size(); i++) {
                Node curr = rt.nodes.get(i);
                Node prev = (i == 0) ? data.depot : rt.nodes.get(i - 1);
                Node next = (i == rt.nodes.size() - 1) ? data.depot : rt.nodes.get(i + 1);
                double cost = prev.distanceTo(curr) + curr.distanceTo(next) - prev.distanceTo(next);
                L.add(new NodeCost(curr, rt, cost));
            }
        }

        while (pool.size() < q && !L.isEmpty()) {
            L.sort((a, b) -> Double.compare(b.costRemoved, a.costRemoved));
            double y = rand.nextDouble();
            int index = (int) (Math.pow(y, pWorst) * L.size());
            if (index >= L.size()) index = L.size() - 1;

            NodeCost worst = L.remove(index);
            pool.add(worst.node);
            worst.route.nodes.remove(worst.node);
            L.removeIf(nc -> nc.node.id == worst.node.id);
        }
    }

    // ==========================================
    // 修复算子
    // ==========================================
    private void repairGreedy(Solution sol, List<Node> pool) {
        List<Node> unassigned = new ArrayList<>(pool);
        // 【核心优化】：按需求降序，优先塞进大件物品，极大提升装箱成功率
        unassigned.sort((a, b) -> Double.compare(b.demand, a.demand));

        while (!unassigned.isEmpty()) {
            Node bestNode = null;
            Route bestRoute = null;
            int bestIndex = -1;
            double minCostInc = Double.MAX_VALUE;

            for (Node iNode : unassigned) {
                for (Route kRoute : sol.routes) {
                    if (kRoute.currentLoad + iNode.demand > data.vehicleCapacity) continue;

                    for (int p = 0; p <= kRoute.nodes.size(); p++) {
                        Node prev = (p == 0) ? data.depot : kRoute.nodes.get(p - 1);
                        Node next = (p == kRoute.nodes.size()) ? data.depot : kRoute.nodes.get(p);
                        double inc = prev.distanceTo(iNode) + iNode.distanceTo(next) - prev.distanceTo(next);
                        if (inc < minCostInc) {
                            minCostInc = inc;
                            bestNode = iNode;
                            bestRoute = kRoute;
                            bestIndex = p;
                        }
                    }
                }
            }

            if (bestNode != null) {
                bestRoute.nodes.add(bestIndex, bestNode);
                bestRoute.updateDistanceAndLoad();
                unassigned.remove(bestNode);
            } else {
                break;
            }
        }
        pool.clear();
        pool.addAll(unassigned);
    }

    private void repairRegret(Solution sol, List<Node> pool) {
        List<Node> unassigned = new ArrayList<>(pool);
        unassigned.sort((a, b) -> Double.compare(b.demand, a.demand));

        while (!unassigned.isEmpty()) {
            Node regretNode = null;
            Route regretRoute = null;
            int regretIndex = -1;
            double maxRegretValue = -1.0;

            for (Node iNode : unassigned) {
                List<Double> incList = new ArrayList<>();
                Route bestRouteForI = null;
                int bestIndexForI = -1;
                double bestIncForI = Double.MAX_VALUE;

                for (Route kRoute : sol.routes) {
                    if (kRoute.currentLoad + iNode.demand > data.vehicleCapacity) {
                        incList.add(Double.MAX_VALUE);
                        continue;
                    }

                    double minIncInRoute = Double.MAX_VALUE;
                    int bestPosInRoute = -1;

                    for (int p = 0; p <= kRoute.nodes.size(); p++) {
                        Node prev = (p == 0) ? data.depot : kRoute.nodes.get(p - 1);
                        Node next = (p == kRoute.nodes.size()) ? data.depot : kRoute.nodes.get(p);
                        double inc = prev.distanceTo(iNode) + iNode.distanceTo(next) - prev.distanceTo(next);
                        if (inc < minIncInRoute) {
                            minIncInRoute = inc;
                            bestPosInRoute = p;
                        }
                    }
                    incList.add(minIncInRoute);
                    if (minIncInRoute < bestIncForI) {
                        bestIncForI = minIncInRoute;
                        bestRouteForI = kRoute;
                        bestIndexForI = bestPosInRoute;
                    }
                }

                Collections.sort(incList);
                if (incList.isEmpty() || incList.get(0) == Double.MAX_VALUE) continue;

                double regretValue = (incList.size() > 1 && incList.get(1) != Double.MAX_VALUE)
                        ? incList.get(1) - incList.get(0)
                        : Double.MAX_VALUE;

                if (regretValue > maxRegretValue) {
                    maxRegretValue = regretValue;
                    regretNode = iNode;
                    regretRoute = bestRouteForI;
                    regretIndex = bestIndexForI;
                }
            }

            if (regretNode != null && regretRoute != null) {
                regretRoute.nodes.add(regretIndex, regretNode);
                regretRoute.updateDistanceAndLoad();
                unassigned.remove(regretNode);
            } else {
                break;
            }
        }
        pool.clear();
        pool.addAll(unassigned);
    }

    // ==========================================
    // 初始解生成 (严格遵循文档的顺序构造)
    // ==========================================
    private Solution generateInitialSolution() {
        Solution sol = new Solution();
        for (int i = 0; i < data.vehicles; i++) sol.routes.add(new Route());

        List<Node> unassigned = new ArrayList<>();
        for (Node n : data.nodes) if (n.id != data.depot.id) unassigned.add(n);

        // 按照文档 9.4.2 规定，每次构造一条可行线路，直到装满才换下一辆车
        for (Route kRoute : sol.routes) {
            while (!unassigned.isEmpty()) {
                Node bestNode = null;
                int bestIndex = -1;
                double minInc = Double.MAX_VALUE;

                for (Node iNode : unassigned) {
                    if (kRoute.currentLoad + iNode.demand > data.vehicleCapacity) continue;

                    for (int p = 0; p <= kRoute.nodes.size(); p++) {
                        Node prev = (p == 0) ? data.depot : kRoute.nodes.get(p - 1);
                        Node next = (p == kRoute.nodes.size()) ? data.depot : kRoute.nodes.get(p);
                        double inc = prev.distanceTo(iNode) + iNode.distanceTo(next) - prev.distanceTo(next);
                        if (inc < minInc) {
                            minInc = inc;
                            bestNode = iNode;
                            bestIndex = p;
                        }
                    }
                }

                if (bestNode != null) {
                    kRoute.nodes.add(bestIndex, bestNode);
                    kRoute.updateDistanceAndLoad();
                    unassigned.remove(bestNode);
                } else {
                    break; // 这辆车装不下了，跳出循环去装下一辆车
                }
            }
        }

        if (!unassigned.isEmpty()) {
            System.err.println("严重警告：初始解生成失败！现有 " + data.vehicles + " 辆车无法满足所有需求，剩余 " + unassigned.size() + " 个顾客。");
            return null;
        }

        sol.evaluate();
        return sol;
    }
}