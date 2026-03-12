package vrp.solver; // 如果你建了 heuristic 子包，这里改成 package vrp.solver.heuristic;

import vrp.model.Node;
import vrp.model.VrpData;
import java.util.*;

public class ABCAlgorithm {
    // ABC算法参数设置
    private  final int MAX_ITERATIONS = 10000; // 单次ABC的最大迭代
    private  final int NUM_FOOD_SOURCES = 25; // 蜜源数量
    private double punishmentFactor = 0.1; // 惩罚因子 (去掉 static，防止多次运行相互干扰)
    private  final double delta = 0.01; // 惩罚因子调整参数

    private VrpData data; // 统一的数据接口

    // 蜜源类，代表一个解。作为内部类保留，因为这是ABC算法专属的结构
    public class FoodSource implements Cloneable {
        public List<Integer> paths;
        public double cost;
        public double dist;
        public double punishment;
        public int trials; // 放弃次数

        public FoodSource(List<Integer> paths) {
            this.paths = paths;
        }

        @Override
        public FoodSource clone() {
            // 注意：必须深度拷贝 List
            FoodSource fs = new FoodSource(new ArrayList<>(this.paths));
            fs.cost = this.cost;
            fs.dist = this.dist;
            fs.punishment = this.punishment;
            fs.trials = this.trials;
            return fs;
        }
    }

    // 构造函数：直接接收清洗好的 VRP 数据
    public ABCAlgorithm(VrpData data) {
        this.data = data;
    }

    // 算法主运行入口
    public FoodSource run() {
        //System.out.println("--- 启动 ABC 人工蜂群算法求解 ---");

        List<FoodSource> foodSources = new ArrayList<>();
        double bestGlobalCost = Double.MAX_VALUE;
        FoodSource bestFoodSource = null;
        FoodSource bestFeasibleSolution = null; // 专门保存纯净（不超载）的最优解

        // 生成初始可行解
        for (int i = 0; i < NUM_FOOD_SOURCES; i++) {
            List<Integer> paths = generateFoodSource();
            FoodSource foodSource = new FoodSource(paths);
            evaluateFoodSource(foodSource, punishmentFactor);
            foodSources.add(foodSource);
        }

        bestFoodSource = findBestFoodSource(foodSources);

        // 进行迭代
        for (int i = 0; i < MAX_ITERATIONS; i++) {
            // 采蜜蜂阶段
            for (int j = 0; j < foodSources.size(); j++) {
                FoodSource newFoodSource = generateNeighbor(foodSources.get(j));
                evaluateFoodSource(newFoodSource, punishmentFactor);

                if (newFoodSource.cost < foodSources.get(j).cost) {
                    foodSources.set(j, newFoodSource);
                } else {
                    foodSources.get(j).trials++;
                }
            }

            // 轮盘赌计算
            double totalFitness = 0.0;
            double[] selectionProbabilities = new double[foodSources.size()];
            for (FoodSource fs : foodSources) {
                totalFitness += 1.0 / fs.cost;
            }
            for (int j = 0; j < foodSources.size(); j++) {
                selectionProbabilities[j] = (1.0 / foodSources.get(j).cost) / totalFitness;
            }

            // 跟随蜂阶段
            for (int j = 0; j < foodSources.size(); j++) {
                int chosenIndex = selectFoodSource(selectionProbabilities);
                FoodSource newFoodSource = foodSources.get(chosenIndex);
                FoodSource neighborFoodSource = generateNeighbor(newFoodSource);
                evaluateFoodSource(neighborFoodSource, punishmentFactor);

                if (neighborFoodSource.cost < foodSources.get(chosenIndex).cost) {
                    foodSources.set(chosenIndex, neighborFoodSource);
                } else {
                    foodSources.get(chosenIndex).trials++;
                }
            }

            // 侦察蜂阶段
            for (int j = 0; j < foodSources.size(); j++) {
                if (foodSources.get(j).trials >= 50 * data.numNodes) {
                    List<Integer> newPaths = generateFoodSource();
                    FoodSource newFoodSource = new FoodSource(newPaths);
                    evaluateFoodSource(newFoodSource, punishmentFactor);
                    foodSources.set(j, newFoodSource);
                }
            }

            // 更新全局最优
            FoodSource currentBest = findBestFoodSource(foodSources);
            if (currentBest.cost < bestGlobalCost) {
                bestGlobalCost = currentBest.cost;
                bestFoodSource = currentBest.clone();
            }
            for (FoodSource fs : foodSources) {
                if (fs.punishment == 0) { // 只要发现不超载的合法解
                    if (bestFeasibleSolution == null || fs.dist < bestFeasibleSolution.dist) {
                        bestFeasibleSolution = fs.clone(); // 赶紧存起来，这个绝对不能丢！
                    }
                }
            }


            // 自适应调整惩罚因子
            long feasibleCount = foodSources.stream().filter(fs -> fs.punishment == 0).count();
            if (feasibleCount > NUM_FOOD_SOURCES * 0.5) {
                punishmentFactor = Math.max(0.0, punishmentFactor - delta);
            } else {
                punishmentFactor = punishmentFactor + delta;
            }

            for (FoodSource fs : foodSources) {
                fs.cost = fs.dist + punishmentFactor * fs.punishment;
            }

            if (bestFoodSource != null) {
                bestFoodSource.cost = bestFoodSource.dist + punishmentFactor * bestFoodSource.punishment;
                bestGlobalCost = bestFoodSource.cost;
            }

           /* if ((i + 1) % (MAX_ITERATIONS / 20 > 0 ? MAX_ITERATIONS / 20 : 1) == 0 || (i + 1) == MAX_ITERATIONS) {
                if (bestFeasibleSolution != null) {
                    System.out.printf("Iter %d: Pure Best Dist=%.2f, punishmentFactor=%.4f%n",
                            i + 1, bestFeasibleSolution.dist, punishmentFactor);
                } else {
                    System.out.printf("Iter %d: 暂无合法解... 当前最优Cost=%.2f%n", i + 1, bestFoodSource.cost);
                }
            }*/
        }
        return bestFoodSource;
    }

    // 轮盘赌获取索引
    private int selectFoodSource(double[] probabilities) {
        Random random = new Random();
        double r = random.nextDouble();
        double cumulativeProbability = 0.0;
        for (int i = 0; i < probabilities.length; i++) {
            cumulativeProbability += probabilities[i];
            if (r <= cumulativeProbability) {
                return i;
            }
        }
        return probabilities.length - 1;
    }

    // 邻域算子
    private FoodSource generateNeighbor(FoodSource foodSource) {
        Random rand = new Random();
        int type = rand.nextInt(3);
        List<Integer> newPaths = new ArrayList<>(foodSource.paths);
        int n = newPaths.size();

        if (n <= 2) return new FoodSource(newPaths); // 防止路径太短报错

        int i = 1 + rand.nextInt(n - 1);
        int j = 1 + rand.nextInt(n - 1);
        while (i == j) {
            j = 1 + rand.nextInt(n - 1);
        }

        if (type == 0) {
            Collections.swap(newPaths, i, j);
        } else if (type == 1) {
            Integer element = newPaths.remove(i);
            if (j > newPaths.size()) j = newPaths.size();
            newPaths.add(j, element);
        } else {
            int start = Math.min(i, j);
            int end = Math.max(i, j);
            Collections.reverse(newPaths.subList(start, end + 1));
        }

        return new FoodSource(newPaths);
    }

    // 找到种群最优
    private FoodSource findBestFoodSource(List<FoodSource> foodSources) {
        FoodSource best = null;
        for (FoodSource fs : foodSources) {
            if (best == null || fs.cost < best.cost) {
                best = fs;
            }
        }
        return best;
    }

    // 评估蜜源的成本和距离
    private void evaluateFoodSource(FoodSource foodSource, double Alpha) {
        double dist = 0.0;
        double[] vehicleLoads = new double[data.vehicles];
        int currentVehicle = -1;
        double punishment = 0.0;

        // 计算距离成本
        for (int i = 0; i < foodSource.paths.size() - 1; i++) {
            Node n1 = data.nodeMap.get(foodSource.paths.get(i));
            Node n2 = data.nodeMap.get(foodSource.paths.get(i + 1));
            dist += n1.distanceTo(n2);
        }
        // 加上首尾回仓库的距离
        Node firstNode = data.nodeMap.get(foodSource.paths.get(0));
        Node lastNode = data.nodeMap.get(foodSource.paths.get(foodSource.paths.size() - 1));
        dist += lastNode.distanceTo(firstNode);

        // 计算负荷成本
        for (int i = 0; i < foodSource.paths.size(); i++) {
            if (foodSource.paths.get(i) == 0) {
                currentVehicle++;
            } else {
                if (currentVehicle >= 0 && currentVehicle < data.vehicles) {
                    vehicleLoads[currentVehicle] += data.nodeMap.get(foodSource.paths.get(i)).demand;
                }
            }
        }

        // 计算惩罚成本
        for (int i = 0; i < data.vehicles; i++) {
            if (vehicleLoads[i] > data.vehicleCapacity) {
                punishment += (vehicleLoads[i] - data.vehicleCapacity);
            }
        }

        foodSource.dist = dist;
        foodSource.punishment = punishment;
        foodSource.cost = dist + Alpha * punishment;
    }

    // 生成初始蜜源
    private List<Integer> generateFoodSource() {
        List<List<Integer>> paths = new ArrayList<>();
        List<Integer> unAssignedCities = new ArrayList<>();

        for (Node node : data.nodes) {
            if (node.id != 0) {
                unAssignedCities.add(node.id);
            }
        }
        Collections.shuffle(unAssignedCities);

        for (int i = 0; i < data.vehicles; i++) {
            paths.add(new ArrayList<>());
            // 确保每辆车至少有一个城市，防止空指针
            if (!unAssignedCities.isEmpty()) {
                paths.get(i).add(unAssignedCities.remove(unAssignedCities.size() - 1));
            }
        }

        // 贪婪分配后续城市
        while (!unAssignedCities.isEmpty()) {
            int getCityId = unAssignedCities.remove(unAssignedCities.size() - 1);
            int bestVehicle = 0;
            int bestPosition = 0;
            double bestCostIncrease = Double.MAX_VALUE;

            for (int i = 0; i < data.vehicles; i++) {
                if (paths.get(i).isEmpty()) continue; // 略过空车

                for (int j = 0; j <= paths.get(i).size(); j++) {
                    int prevCityId = (j == 0) ? 0 : paths.get(i).get(j - 1);
                    int nextCityId = (j == paths.get(i).size()) ? 0 : paths.get(i).get(j);

                    Node prev = data.nodeMap.get(prevCityId);
                    Node curr = data.nodeMap.get(getCityId);
                    Node next = data.nodeMap.get(nextCityId);

                    double costIncrease = prev.distanceTo(curr) + curr.distanceTo(next) - prev.distanceTo(next);

                    if (costIncrease < bestCostIncrease) {
                        bestCostIncrease = costIncrease;
                        bestVehicle = i;
                        bestPosition = j;
                    }
                }
            }
            paths.get(bestVehicle).add(bestPosition, getCityId);
        }

        // 拼装最终路径，用0分割
        List<Integer> finalPaths = new ArrayList<>();
        for (int i = 0; i < paths.size(); i++) {
            finalPaths.add(0);
            finalPaths.addAll(paths.get(i));
        }
        return finalPaths;
    }
}