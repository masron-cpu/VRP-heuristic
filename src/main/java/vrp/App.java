package vrp;

import vrp.model.Node;
import vrp.model.VrpData;
import vrp.solver.ABCAlgorithm;
import vrp.solver.ALNSAlgorithm;
import vrp.solver.VNSAlgorithm;
import vrp.util.DataReader;

import java.io.FileWriter;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class App {

    // 配置你的 CSV 数据源路径
    private static final String DATA_FILE_PATH = "C:\\Users\\DELL\\Desktop\\javaCode\\jiangyi\\VRP\\src\\main\\resources\\vrpnc2.csv";

    // 配置你的实验结果日志输出路径
    private static final String LOG_FILE_PATH = "C:\\Users\\DELL\\Desktop\\javaCode\\jiangyi\\VRP_Experiment_Log.txt";

    public static void main(String[] args) {
        try {
            // 1. 读取数据
            System.out.println("正在读取网络数据...");
            VrpData data = DataReader.readVrpData(DATA_FILE_PATH);
            System.out.println("数据读取成功！节点总数: " + data.numNodes + ", 车辆数: " + data.vehicles);

            // 写入日志分隔符，代表一次新的实验运行
            writeLogHeader(data);

            // ==========================================
            // 2. 运行 VNS (变邻域搜索)
            // ==========================================
            long startVNS = System.currentTimeMillis();
            VNSAlgorithm vns = new VNSAlgorithm(data);
            List<VNSAlgorithm.Route> vnsBestSol = vns.solve(10000);
            long timeVNS = System.currentTimeMillis() - startVNS;

            String routeStrVNS = extractVnsRoutes(vnsBestSol, data.depot);
            saveResultToLog("VNS (变邻域搜索)", vns.calcTotalDistance(vnsBestSol), timeVNS, routeStrVNS);

            // ==========================================
            // 3. 运行 ABC (人工蜂群)
            // ==========================================
            long startABC = System.currentTimeMillis();
            ABCAlgorithm abc = new ABCAlgorithm(data);
            ABCAlgorithm.FoodSource abcBestSol = abc.run();
            long timeABC = System.currentTimeMillis() - startABC;

            String routeStrABC = extractAbcRoutes(abcBestSol.paths);
            saveResultToLog("ABC (人工蜂群)", abcBestSol.cost, timeABC, routeStrABC);

            // ==========================================
            // 4. 运行 ALNS (自适应大邻域搜索)
            // ==========================================
            long startALNS = System.currentTimeMillis();
            ALNSAlgorithm alns = new ALNSAlgorithm(data);
            ALNSAlgorithm.Solution alnsBestSol = alns.solve();
            long timeALNS = System.currentTimeMillis() - startALNS;

            String routeStrALNS = extractAlnsRoutes(alnsBestSol.routes, data.depot);
            saveResultToLog("ALNS (自适应大邻域搜索)", alnsBestSol.cost, timeALNS, routeStrALNS);

            System.out.println("\n🎉 所有算法运行完毕！详细结果已保存至: " + LOG_FILE_PATH);

        } catch (Exception e) {
            System.err.println("程序执行出错: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // ==========================================
    // 日志与格式化工具方法
    // ==========================================

    private static void writeLogHeader(VrpData data) {
        String timeStamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        String header = String.format("\n========================================================\n" +
                        "实验时间: %s\n" +
                        "数据集信息: 节点数=%d, 车辆数=%d, 车辆容量=%.1f\n" +
                        "========================================================",
                timeStamp, data.numNodes, data.vehicles, data.vehicleCapacity);

        System.out.println(header);
        appendToFile(header);
    }

    private static void saveResultToLog(String algoName, double cost, long timeMs, String routeDetails) {
        String result = String.format("\n[%s] 寻优结果:\n" +
                        " -> 总行驶距离 (Cost): %.4f\n" +
                        " -> 算法总耗时: %d ms\n" +
                        " -> 详细路线分配:\n%s",
                algoName, cost, timeMs, routeDetails);

        System.out.println(result);
        appendToFile(result);
    }

    private static void appendToFile(String content) {
        try (PrintWriter out = new PrintWriter(new FileWriter(LOG_FILE_PATH, true))) {
            out.println(content);
        } catch (Exception e) {
            System.err.println("写入日志文件失败: " + e.getMessage());
        }
    }

    // --- 路线提取辅助方法 ---

    private static String extractVnsRoutes(List<VNSAlgorithm.Route> routes, Node depot) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < routes.size(); i++) {
            sb.append("    车辆 ").append(i + 1).append(" (载重: ").append(routes.get(i).currentLoad).append("): ");
            sb.append(depot.id).append(" -> ");
            for (Node c : routes.get(i).nodes) {
                sb.append(c.id).append(" -> ");
            }
            sb.append(depot.id).append("\n");
        }
        return sb.toString();
    }

    private static String extractAlnsRoutes(List<ALNSAlgorithm.Route> routes, Node depot) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < routes.size(); i++) {
            sb.append("    车辆 ").append(i + 1).append(" (载重: ").append(routes.get(i).currentLoad).append("): ");
            sb.append(depot.id).append(" -> ");
            for (Node c : routes.get(i).nodes) {
                sb.append(c.id).append(" -> ");
            }
            sb.append(depot.id).append("\n");
        }
        return sb.toString();
    }

    // 针对 ABC 算法特殊的 [0, 1, 2, 0, 3, 4] 数组格式提取路线
    private static String extractAbcRoutes(List<Integer> paths) {
        StringBuilder sb = new StringBuilder();
        int vId = 0;
        for (int i = 0; i < paths.size(); i++) {
            if (paths.get(i) == 0) {
                if (i > 0) sb.append("0\n");
                vId++;
                sb.append("    车辆 ").append(vId).append(": 0 -> ");
            } else {
                sb.append(paths.get(i)).append(" -> ");
            }
        }
        sb.append("0\n");
        return sb.toString();
    }
}