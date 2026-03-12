package vrp.util;

import vrp.model.Node;
import vrp.model.VrpData;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.List;

public class DataReader {

    // 静态方法，直接调用 DataReader.readVrpData(路径) 就能拿到所有数据
    public static VrpData readVrpData(String fileName) throws Exception {
        BufferedReader br = new BufferedReader(new FileReader(fileName));
        String line;

        // 1. 读取全局参数 (跳过第一行表头，读第二行)
        br.readLine();
        line = br.readLine();
        String[] parts = line.split(",");
        int numCities = Integer.parseInt(parts[0].trim());
        int vehicles = Integer.parseInt(parts[1].trim());
        double capacity = Double.parseDouble(parts[2].trim());

        // 2. 读取节点数据 (跳过节点表头)
        br.readLine();
        List<Node> nodes = new ArrayList<>();

        while ((line = br.readLine()) != null) {
            // 防止读到空行报错
            if (line.trim().isEmpty()) continue;

            parts = line.split(",");
            int id = Integer.parseInt(parts[0].trim());
            double x = Double.parseDouble(parts[1].trim());
            double y = Double.parseDouble(parts[2].trim());
            double serveTime = Double.parseDouble(parts[3].trim());
            double demand = Double.parseDouble(parts[4].trim());

            nodes.add(new Node(id, x, y, serveTime, demand));
        }
        br.close();

        // 3. 组装成 VrpData 对象返回
        return new VrpData(numCities, vehicles, capacity, nodes);
    }
}