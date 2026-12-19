/* 枢创车站站场基础设施核验库
 * 仅收录有可追溯依据的数据；未知值保持 null，不用地图几何数量冒充股道数。
 * OSM 数据按 ODbL 使用，保留来源与查询时间。
 */
window.SC_RAIL_STATION_INFRASTRUCTURE = {
  "VNP": {
    "stationName": "北京南",
    "stationCode": "VNP",
    "platformCount": 13,
    "trackCount": 24,
    "yardBreakdown": [
      { "name": "普速场", "platformCount": 3, "trackCount": 5, "platformNumbers": "1—5" },
      { "name": "京沪高速场", "platformCount": 6, "trackCount": 12, "platformNumbers": "6—17" },
      { "name": "京津城际场", "platformCount": 4, "trackCount": 7, "platformNumbers": "18—24" }
    ],
    "verificationLevel": "B",
    "verificationStatus": "已核实（出版技术文献，地图交叉核对）",
    "verifiedAt": "2026-12-20",
    "scopeNote": "统计国铁北京南站站场，不含地铁站场、动车段内部线路及站外联络线。",
    "primarySource": {
      "type": "published_technical_book",
      "title": "《北京奥运交通丛书之四——北京奥运交通建设》",
      "authors": ["刘小明", "周正宇", "姜帆", "孙中阁"],
      "publisher": "人民交通出版社",
      "year": 2010,
      "page": 97,
      "evidence": "书中列明北京南站13座站台、24股铁轨，并分列普速场3台5线、京沪高速场6台12线、京津城际场4台7线。",
      "url": null
    },
    "crossCheck": {
      "source": "OpenStreetMap / Overpass API",
      "license": "ODbL",
      "queriedAt": "2026-12-19T18:08:36Z",
      "stationElement": { "type": "node", "id": 539260172 },
      "platformWayIds": [43045226, 43045227, 43045228, 43045229, 43045230, 43045231, 43045232, 43045233, 43045234, 43045235, 43045236, 43045238, 43045239],
      "observation": "OSM站台对象名称中可见1—24号站台编号；多个相邻编号共用同一站台面对象。",
      "limitation": "OSM对象数和编号仅用于核对站场编号及布局线索，不作为站台数量或股道数量的独立计算依据。"
    }
  }
};
