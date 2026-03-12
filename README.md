# VRP-heuristic (车辆路径问题启发式算法研究)

本项目主要研究并实现了多种经典的启发式与超启发式算法，用于解决物流配送中的车辆路径优化问题（Vehicle Routing Problem, VRP）。

## 🚀 实现算法
目前项目中已集成以下核心算法：
* **ABC (Artificial Bee Colony)**: 人工蜂群算法，通过模拟蜜蜂采蜜行为进行全局寻优。
* **ALNS (Adaptive Large Neighborhood Search)**: 自适应大邻域搜索算法，具有极强的局部搜索能力和鲁棒性。
* **VNS (Variable Neighborhood Search)**: 变邻域搜索算法，通过系统性地改变邻域结构来跳出局部最优。

## 🛠️ 技术栈
* **开发语言**: Java
* **项目管理**: Maven
* **核心模块**:
    * `model`: 定义 VRP 问题的基础模型（如 Node, VrpData）。
    * `solver`: 存放各类启发式算法的具体实现。
    * `util`: 数据读取（DataReader）与结果导出（DataExporter）工具。

## 📊 实验数据
项目 `src/main/resources` 目录下包含了常用的 VRP 测试算例（如 `vrpnc1.csv` 等），支持自定义数据导入。

## 📖 使用说明
1. 环境要求：JDK 8+，Maven。
2. 运行 `src/main/java/vrp/App.java` 即可开始单次算法求解。
3. 运行 `BatchRunner.java` 可进行多算例、多算法的批量测试。
