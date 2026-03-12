package vrp.model;

public class Node {
    public int id;
    public double x;
    public double y;
    public double serveTime;
    public double demand;

    public Node(int id, double x, double y, double serveTime, double demand) {
        this.id = id;
        this.x = x;
        this.y = y;
        this.serveTime = serveTime;
        this.demand = demand;
    }

    // 计算到另一个节点的欧式距离
    public double distanceTo(Node other) {
        double dx = this.x - other.x;
        double dy = this.y - other.y;
        return Math.sqrt(dx * dx + dy * dy);
    }
}