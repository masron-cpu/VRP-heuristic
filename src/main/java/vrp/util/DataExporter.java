package vrp.util;

import vrp.model.Node;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.util.List;

public class DataExporter {

    // 1. 导出收敛曲线数据 (迭代次数 vs 目标函数值)
    public static void exportConvergence(String filePath, List<Double> history) {
        try (PrintWriter pw = new PrintWriter(new FileWriter(filePath))) {
            pw.println("Iteration,Cost"); // 写入表头
            for (int i = 0; i < history.size(); i++) {
                pw.println((i + 1) + "," + history.get(i));
            }
            System.out.println("成功导出收敛曲线数据: " + filePath);
        } catch (Exception e) {
            System.err.println("导出收敛数据失败: " + e.getMessage());
        }
    }

    // 2. 导出最终路径数据 (用于画拓扑连线图)
    public static void exportRoutes(String filePath, List<List<Node>> routes) {
        try (PrintWriter pw = new PrintWriter(new FileWriter(filePath))) {
            pw.println("VehicleID,Sequence,NodeID,X,Y,Demand"); // 写入表头
            for (int i = 0; i < routes.size(); i++) {
                List<Node> route = routes.get(i);
                for (int j = 0; j < route.size(); j++) {
                    Node node = route.get(j);
                    // 记录：车辆编号, 访问顺序, 节点ID, X坐标, Y坐标, 需求量
                    pw.println((i + 1) + "," + j + "," + node.id + "," + node.x + "," + node.y + "," + node.demand);
                }
            }
            System.out.println("成功导出路径连线数据: " + filePath);
        } catch (Exception e) {
            System.err.println("导出路径数据失败: " + e.getMessage());
        }
    }
}
