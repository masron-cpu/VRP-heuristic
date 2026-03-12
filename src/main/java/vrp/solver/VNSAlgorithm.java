package vrp.solver;

import vrp.model.Node;
import vrp.model.VrpData;

import java.util.*;

public class VNSAlgorithm {

    private VrpData data;

    // --- 1. 基础数据结构 (VNS专属解结构) ---
    public class Route {
        public List<Node> nodes = new ArrayList<>();
        public double currentLoad = 0.0;
        public double totalDistance = 0.0;

        // 深度拷贝用于局部搜索和扰动尝试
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

    // 构造函数接收统一数据
    public VNSAlgorithm(VrpData data) {
        this.data = data;
    }

    // --- 2. 初始解生成 (贪婪并行插入) ---
    public List<Route> generateInitialSolution() {
        List<Route> routes = new ArrayList<>();
        for (int i = 0; i < data.vehicles; i++) {
            routes.add(new Route());
        }

        List<Node> customers = new ArrayList<>();
        for (Node c : data.nodes) {
            if (c.id != data.depot.id) customers.add(c);
        }

        // 按需求量降序
        customers.sort((c1, c2) -> Double.compare(c2.demand, c1.demand));

        int h = 0;
        for (int k = 0; k < data.vehicles && h < customers.size(); k++) {
            routes.get(k).nodes.add(customers.get(h++));
            routes.get(k).updateDistanceAndLoad();
        }

        while (h < customers.size()) {
            Node customer = customers.get(h);
            Route bestRoute = null;
            int bestPos = -1;
            double minCostInc = Double.MAX_VALUE;

            for (Route r : routes) {
                if (r.currentLoad + customer.demand > data.vehicleCapacity) continue;

                for (int p = 0; p <= r.nodes.size(); p++) {
                    double oldDist = r.totalDistance;
                    r.nodes.add(p, customer);
                    r.updateDistanceAndLoad();
                    double inc = r.totalDistance - oldDist;

                    if (inc < minCostInc) {
                        minCostInc = inc;
                        bestRoute = r;
                        bestPos = p;
                    }
                    r.nodes.remove(p);
                    r.updateDistanceAndLoad();
                }
            }

            if (bestRoute != null) {
                bestRoute.nodes.add(bestPos, customer);
                bestRoute.updateDistanceAndLoad();
            } else {
                System.err.println("警告: 顾客 ID " + customer.id + " 无法分配，请检查车辆容量或数量！");
            }
            h++;
        }
        return routes;
    }

    // --- 3. 扰动算子 (Shaking) ---
    public List<Route> shaking(List<Route> currentSol, int e, Random rand) {
        List<Route> shakenSol = deepCopySol(currentSol);
        for (int step = 0; step < e; step++) {
            int r1Idx = rand.nextInt(data.vehicles);
            int r2Idx = rand.nextInt(data.vehicles);
            if (r1Idx == r2Idx) continue;

            Route r1 = shakenSol.get(r1Idx);
            Route r2 = shakenSol.get(r2Idx);
            if (r1.nodes.isEmpty() || r2.nodes.isEmpty()) continue;

            int len1 = rand.nextInt(r1.nodes.size()) + 1;
            int start1 = rand.nextInt(r1.nodes.size() - len1 + 1);
            int len2 = rand.nextInt(r2.nodes.size()) + 1;
            int start2 = rand.nextInt(r2.nodes.size() - len2 + 1);

            List<Node> sub1 = new ArrayList<>(r1.nodes.subList(start1, start1 + len1));
            List<Node> sub2 = new ArrayList<>(r2.nodes.subList(start2, start2 + len2));

            double loadSub1 = sub1.stream().mapToDouble(c -> c.demand).sum();
            double loadSub2 = sub2.stream().mapToDouble(c -> c.demand).sum();

            // 检查容量可行性
            if (r1.currentLoad - loadSub1 + loadSub2 <= data.vehicleCapacity &&
                    r2.currentLoad - loadSub2 + loadSub1 <= data.vehicleCapacity) {

                r1.nodes.subList(start1, start1 + len1).clear();
                r1.nodes.addAll(start1, sub2);
                r2.nodes.subList(start2, start2 + len2).clear();
                r2.nodes.addAll(start2, sub1);

                r1.updateDistanceAndLoad();
                r2.updateDistanceAndLoad();
            }
        }
        return shakenSol;
    }

    // --- 4. 局部搜索 (Local Search) ---
    public List<Route> localSearch(List<Route> sol) {
        List<Route> newSol = deepCopySol(sol);
        boolean improved = true;

        while (improved) {
            improved = false;
            for (Route r : newSol) {
                if (singleRouteOptimization(r)) improved = true;
            }

            for (int i = 0; i < newSol.size(); i++) {
                for (int j = i + 1; j < newSol.size(); j++) {
                    if (twoRouteExchange(newSol.get(i), newSol.get(j))) improved = true;
                }
            }
        }
        return newSol;
    }

    private boolean singleRouteOptimization(Route r) {
        if (r.nodes.size() < 2) return false;
        boolean improved = false;
        double bestDist = r.totalDistance;

        for (int len = 2; len <= Math.min(3, r.nodes.size()); len++) {
            for (int start = 0; start <= r.nodes.size() - len; start++) {
                List<Node> sub = new ArrayList<>(r.nodes.subList(start, start + len));
                Collections.reverse(sub);

                List<Node> oldSub = new ArrayList<>(r.nodes.subList(start, start + len));
                r.nodes.subList(start, start + len).clear();
                r.nodes.addAll(start, sub);
                r.updateDistanceAndLoad();

                if (r.totalDistance < bestDist - 1e-6) {
                    bestDist = r.totalDistance;
                    improved = true;
                } else {
                    r.nodes.subList(start, start + len).clear();
                    r.nodes.addAll(start, oldSub);
                    r.updateDistanceAndLoad();
                }
            }
        }
        return improved;
    }

    private boolean twoRouteExchange(Route r1, Route r2) {
        if (r1.nodes.isEmpty() || r2.nodes.isEmpty()) return false;

        for (int i = 0; i < r1.nodes.size(); i++) {
            for (int j = 0; j < r2.nodes.size(); j++) {
                Node c1 = r1.nodes.get(i);
                Node c2 = r2.nodes.get(j);

                if (r1.currentLoad - c1.demand + c2.demand <= data.vehicleCapacity &&
                        r2.currentLoad - c2.demand + c1.demand <= data.vehicleCapacity) {

                    double oldDist = r1.totalDistance + r2.totalDistance;

                    r1.nodes.set(i, c2);
                    r2.nodes.set(j, c1);
                    r1.updateDistanceAndLoad();
                    r2.updateDistanceAndLoad();

                    if (r1.totalDistance + r2.totalDistance < oldDist - 1e-6) {
                        return true;
                    } else {
                        r1.nodes.set(i, c1);
                        r2.nodes.set(j, c2);
                        r1.updateDistanceAndLoad();
                        r2.updateDistanceAndLoad();
                    }
                }
            }
        }
        return false;
    }

    // --- 工具方法 ---
    private List<Route> deepCopySol(List<Route> sol) {
        List<Route> copy = new ArrayList<>();
        for (Route r : sol) copy.add(r.cloneRoute());
        return copy;
    }

    public double calcTotalDistance(List<Route> sol) {
        return sol.stream().mapToDouble(r -> r.totalDistance).sum();
    }

    // --- 5. VNS 主算法 ---
    public List<Route> solve(int maxIterations) {
        //System.out.println("--- 启动 VNS 变邻域搜索算法求解 ---");
        List<Route> X = generateInitialSolution();
        List<Route> Xbest = deepCopySol(X);
        int e = 1;
        int t = 0;
        Random rand = new Random();

        //System.out.println("VNS 初始解距离: " + calcTotalDistance(X));

        while (t < maxIterations) {
            List<Route> X_prime = shaking(X, e, rand);
            List<Route> X_double_prime = localSearch(X_prime);

            double cost_X_double_prime = calcTotalDistance(X_double_prime);
            double cost_X = calcTotalDistance(X);

            if (cost_X_double_prime < cost_X) {
                X = deepCopySol(X_double_prime);
                e = 1;
            } else {
                e++;
            }

            if (cost_X_double_prime < calcTotalDistance(Xbest)) {
                Xbest = deepCopySol(X_double_prime);
                //System.out.println("VNS 迭代 " + t + " 找到更优解: " + calcTotalDistance(Xbest));
            }

            if (e > 10) e = 1;
            t++;
        }
        return Xbest;
    }
}