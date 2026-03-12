package vrp.model;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class VrpData {
    public int numNodes;
    public int vehicles;
    public double vehicleCapacity;

    public List<Node> nodes;           // 存放所有节点的列表
    public Map<Integer, Node> nodeMap; // 方便通过 ID 快速查找节点
    public Node depot;                 // 配送中心/仓库

    public VrpData(int numNodes, int vehicles, double vehicleCapacity, List<Node> nodes) {
        this.numNodes = numNodes;
        this.vehicles = vehicles;
        this.vehicleCapacity = vehicleCapacity;
        this.nodes = nodes;

        this.nodeMap = new HashMap<>();
        for (Node n : nodes) {
            this.nodeMap.put(n.id, n);
            // 默认将 id 为 0 的节点作为仓库 (Depot)
            if (n.id == 0) {
                this.depot = n;
            }
        }
        // 如果数据里没有 id=0 的节点，就把第一个节点当仓库
        if (this.depot == null && !nodes.isEmpty()) {
            this.depot = nodes.get(0);
        }
    }
}