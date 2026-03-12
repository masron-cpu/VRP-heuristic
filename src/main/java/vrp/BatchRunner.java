package vrp;

import vrp.model.VrpData;
import vrp.solver.ABCAlgorithm;
import vrp.solver.ALNSAlgorithm;
import vrp.solver.VNSAlgorithm;
import vrp.util.DataReader;

import java.util.List;

public class BatchRunner {

    // 配置你的 CSV 数据源路径 (请根据需要修改为你实际的测试集路径，比如 vrpnc2.csv)
    private static final String DATA_FILE_PATH = "C:\\Users\\DELL\\Desktop\\javaCode\\jiangyi\\VRP\\src\\main\\resources\\vrpnc4.csv";

    // 设置每个算法重复运行的次数
    private static final int RUN_TIMES = 10;

    public static void main(String[] args) {
        try {
            System.out.println("正在读取网络数据...");
            VrpData data = DataReader.readVrpData(DATA_FILE_PATH);
            System.out.println("数据读取成功！");
            System.out.println("=================================================");
            System.out.println("开始批量性能测试 (每个算法独立运行 " + RUN_TIMES + " 次)");
            System.out.println("请耐心等待，由于禁用了中间日志，控制台可能暂时没有输出...");
            System.out.println("=================================================\n");



            // 2. 测试 ABC 算法
            double totalCostABC = 0;
            long totalTimeABC = 0;
            for (int i = 0; i < RUN_TIMES; i++) {
                long start = System.currentTimeMillis();
                ABCAlgorithm abc = new ABCAlgorithm(data);
                ABCAlgorithm.FoodSource bestSol = abc.run();
                totalTimeABC += (System.currentTimeMillis() - start);
                totalCostABC += bestSol.cost;
            }
            double avgCostABC = totalCostABC / RUN_TIMES;
            double avgTimeABC = (double) totalTimeABC / RUN_TIMES;
            System.out.printf("[ABC 算法]  平均 Cost: %8.2f  |  平均耗时: %8.2f ms%n", avgCostABC, avgTimeABC);

            // 1. 测试 VNS 算法
            double totalCostVNS = 0;
            long totalTimeVNS = 0;
            for (int i = 0; i < RUN_TIMES; i++) {
                long start = System.currentTimeMillis();
                VNSAlgorithm vns = new VNSAlgorithm(data);
                List<VNSAlgorithm.Route> bestSol = vns.solve(10000); // 假设迭代1000次
                totalTimeVNS += (System.currentTimeMillis() - start);
                totalCostVNS += vns.calcTotalDistance(bestSol);
            }
            double avgCostVNS = totalCostVNS / RUN_TIMES;
            double avgTimeVNS = (double) totalTimeVNS / RUN_TIMES;
            System.out.printf("[VNS 算法]  平均 Cost: %8.2f  |  平均耗时: %8.2f ms%n", avgCostVNS, avgTimeVNS);

            // 3. 测试 ALNS 算法
            double totalCostALNS = 0;
            long totalTimeALNS = 0;
            for (int i = 0; i < RUN_TIMES; i++) {
                long start = System.currentTimeMillis();
                ALNSAlgorithm alns = new ALNSAlgorithm(data);
                ALNSAlgorithm.Solution bestSol = alns.solve(); // 假设内部迭代10000次
                totalTimeALNS += (System.currentTimeMillis() - start);
                totalCostALNS += bestSol.cost;
            }
            double avgCostALNS = totalCostALNS / RUN_TIMES;
            double avgTimeALNS = (double) totalTimeALNS / RUN_TIMES;
            System.out.printf("[ALNS算法]  平均 Cost: %8.2f  |  平均耗时: %8.2f ms%n", avgCostALNS, avgTimeALNS);

            System.out.println("\n=================================================");
            System.out.println("🎉 批量性能测试完成！");

        } catch (Exception e) {
            System.err.println("测试执行出错: " + e.getMessage());
            e.printStackTrace();
        }
    }
}