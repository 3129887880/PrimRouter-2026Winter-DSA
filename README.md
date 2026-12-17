# PrimRouter — 基于 Dijkstra 算法的路由器 PRIM 路由协议设计与实现

2026 年冬《数据结构与算法》课程设计（第 20 题，难度 ***）

项目地址：https://github.com/3129887880/PrimRouter-2026Winter-DSA

## 项目简介

本项目模拟路由器网络中的路由选择过程：用手写数据结构存储网络拓扑，用 Dijkstra 算法计算最短路径，并按 PRIM 路由协议的思想在拓扑变化时动态重算、维护每个路由器的路由表。系统提供浏览器可视化界面，支持拓扑的增删改、路由表查看、最短路径高亮、Dijkstra 执行过程动画演示，并内置性能评估模块。

## 功能特性

- 拓扑管理：添加/删除路由器节点，添加/删除链路，修改链路权重；任何拓扑变化后自动重算全部路由表
- 路由表与最短路径：选择源路由器查看路由表（目的节点、下一跳、距离），点击任意行在拓扑图上高亮最短路径并显示总距离
- Dijkstra 动画演示：后端记录算法 select / relax 步骤，前端逐步播放（确认顺序、松弛边、当前距离）
- 性能评估：在不同网络规模、连接密度、权重范围下随机生成拓扑，对比朴素 Dijkstra 与堆优化 Dijkstra 的耗时，并校验两种实现结果一致及下一跳合法
- 多线程：拓扑变化重算全部路由表时按 CPU 核数开线程，并行计算各源路由表
- 手写数据结构：链式前向星、拉链哈希表、索引小根堆等均为手写，不使用 `java.util` 集合类

## 技术栈

- 后端：Java 17、Spring Boot 4.2.0、Maven
- 前端：原生 HTML / CSS / JavaScript + Canvas（单文件 `index.html`，无构建工具）
- 通信：REST / JSON

## 目录结构

```
src/main/java/com/guanfu/primrouter/
├── PrimRouterApplication.java
├── controller/
│   ├── RouterController.java      REST 接口（topology/node/edge/table/route/demo/assessment 等）
│   └── HelloController.java       健康检查
├── model/
│   ├── Graph.java                 手写链式前向星（顶点、边、删边、扩容）
│   ├── RouterGraph.java           继承 Graph，维护 名称 ↔ id 映射
│   ├── RoutingTable.java          路由表：dist[] 与 nxt[]
│   ├── Dijkstra.java              朴素版与堆优化版 Dijkstra，含演示步骤记录
│   ├── Prim.java                  PRIM 路由协议门面：拓扑变化重算路由表、多线程并行、路由查询
│   ├── Assessment.java            性能评估：随机造图、计时、准确性校验
│   └── Pair.java                  手写二元组 record
└── util/
    ├── Map.java                   手写哈希表（拉链法）
    ├── Hash.java                  手写字符串哈希
    ├── Find.java                  数组查找
    └── MinHeap.java               手写索引小根堆
src/main/resources/static/index.html   前端页面（拓扑绘制、路由表、演示、评估）
```

## 核心设计

### 存储结构

- `Graph`：链式前向星。用 `head / to / weight / nxt / deadEdge` 等数组存边；一条无向逻辑边对应两条实边，占相邻槽位 `2k` 与 `2k+1`，反向边槽号为 `e ^ 1`。删除用 `deadEdge` 标记，死边过多时 `compactDeadEdge` 压缩重建；`freeId` 回收删除顶点的 id；`exNode / exEdge` 成倍扩容。
- `RouterGraph extends Graph`：用 `nameToId`（手写 `Map`）与 `idToName` 数组做路由器名称与 id 的双向映射，对外接口都以名称为参数。
- `MinHeap`：手写索引小根堆，`node[]` 存顶点、`key[]` 存距离、`pos[]` 记顶点在堆中的位置，支持 `push / decrease / pop / contains`。
- 其余：`Map` 为拉链法哈希表，`Hash` 为字符串哈希，`Find` 为数组查找。

### 算法

- 朴素 Dijkstra（`Dijkstra.computeNormal`）：每轮扫描未确认顶点取 `dist` 最小者，松弛其邻边，复杂度 O(V² + E)。
- 堆优化 Dijkstra（`Dijkstra.computeHeap`）：用 `MinHeap` 取 `dist` 最小者，松弛成功时 `decrease` 或 `push`，复杂度 O((V+E)log V)。两版都会生成 `RoutingTable`（`dist` 为最短距离，`nxt` 为从源到该目的地的第一跳）。
- 演示步骤记录：Dijkstra 用静态数组 `traceFrom / traceTo / traceBefore / traceAfter` 记录 select 与 relax 步骤，由 `GET /api/demo?src=` 返回给前端播放；`traceOn` 开关在并行计算和性能评估时关闭。
- PRIM 路由协议：`Prim` 维护 `RouterGraph` 与 `RoutingTable[]`。任意加点、删点、加边、删边、改权重成功后调用 `refRoutingTables()` 重算全部路由表；计算时按 `min(CPU 核数, maxNodeNum)` 开线程，每个线程按 `i = start; i += threads` 分配源顶点，并行调用 `Dijkstra.computeHeap`，`join` 后返回结果。
- 并发安全：`RouterController` 所有接口均为 `synchronized`，同一时刻只处理一个请求，避免共享的 `Prim` 与 Dijkstra 静态 trace 数组发生竞争。
- 性能评估：`Assessment` 用自写 LCG 随机数按指定的顶点数、连接密度、权重范围生成随机图（种子取 `System.nanoTime()`，每次不同），分别计时两种 Dijkstra（重复 3 次取平均），并校验两版 `dist` 完全一致、`nxt` 满足 `dist[s][d] = w(s,n) + dist[n][d]`。

## REST 接口

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/topology` | 获取拓扑 `{nodes, edges}` |
| POST | `/api/node` | 添加节点，请求体 `{"name":"R1"}` |
| DELETE | `/api/node/{name}` | 删除节点 |
| POST | `/api/edge` | 添加链路，请求体 `{"u":"R1","v":"R2","weight":4}` |
| PUT | `/api/edge` | 修改链路权重，请求体同上 |
| DELETE | `/api/edge?u=R1&v=R2` | 删除链路 |
| GET | `/api/table?src=R1` | 获取源路由器的路由表 |
| GET | `/api/route?src=R1&dst=R8` | 获取最短路径 `{reachable, distance, path}` |
| GET | `/api/demo?src=R1` | 获取 Dijkstra 演示步骤数组 |
| POST | `/api/sample` | 载入 8 节点 13 边示例拓扑 |
| GET | `/api/assessment` | 运行性能评估，返回 8 个场景结果 |

## 运行方式

环境要求：JDK 17、Maven（项目自带 Maven Wrapper）。

Windows：

```
mvnw.cmd spring-boot:run
```

Linux / macOS：

```
./mvnw spring-boot:run
```

启动后打开浏览器访问：

http://localhost:8080/index.html

首次打开为空白拓扑，点击左侧「载入示例拓扑」即可得到 R1~R8 示例网络。

## 使用说明

1. 左栏可添加节点、添加链路、删除节点、删除链路、修改权重（节点名不能为空或重复，链路权重必须为正整数）。
2. 右栏选择源节点后显示其路由表（目的节点 / 下一跳 / 距离）；点击表格任意一行，在画布上高亮对应最短路径并显示总距离。
3. 点击「Dijkstra 演示」可动画播放从当前源节点出发的 Dijkstra 执行过程。
4. 点击「运行性能评估」运行 8 个内置场景，显示点数、边数、两版耗时与加速比。

## 性能评估示例

以下为一次实测结果（随机图种子取 `System.nanoTime()`，每次运行生成的图略有不同）：

| 权重范围 | 顶点数 | 边数 | 朴素 Dijkstra (ms) | 堆优化 Dijkstra (ms) | 加速比 |
| --- | ---: | ---: | ---: | ---: | ---: |
| 1~10 | 50 | 348 | 0.54 | 0.36 | 1.52 |
| 1~10 | 100 | 1465 | 3.63 | 2.34 | 1.55 |
| 1~10 | 200 | 5989 | 26.36 | 20.59 | 1.28 |
| 1~10 | 300 | 13485 | 82.84 | 53.26 | 1.56 |
| 1~10 | 100（密度 10%） | 525 | 2.98 | 1.36 | 2.19 |
| 1~10 | 100（密度 60%） | 2995 | 4.62 | 3.78 | 1.22 |
| 1~1000 | 100 | 1494 | 3.99 | 2.64 | 1.51 |
| 1~100000 | 100 | 1450 | 3.88 | 2.57 | 1.51 |

堆优化在稀疏大图上优势更明显，随着图变稠密，朴素算法内层扫描开销相对变小，加速比下降但不低于 1；权重范围不影响时间复杂度。所有场景两版最短距离一致、下一跳校验通过。
