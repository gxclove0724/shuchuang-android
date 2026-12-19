/* 枢创 1.0.6.8 四座枢纽车站站场信息展示
 * 已核实数据与待核实线索严格区分；待核实数字仅作UI预览，不作为正式统计结论。
 * OSM-derived identifiers and observations: © OpenStreetMap contributors, ODbL.
 */
window.SC_RAIL_STATION_INFRASTRUCTURE = {
  "VNP": {
    stationName:"北京南",stationCode:"VNP",
    platformCount:13,trackCount:24,status:"verified",verificationLevel:"B",
    verificationStatus:"已核实（出版技术文献，地图交叉核对）",
    verifiedAt:"2026-12-20",
    scopeNote:"统计国铁北京南站站场，不含地铁站场、动车段内部线路及站外联络线。",
    yardBreakdown:[
      {name:"普速场",platformCount:3,trackCount:5,platformNumbers:"1—5"},
      {name:"京沪高速场",platformCount:6,trackCount:12,platformNumbers:"6—17"},
      {name:"京津城际场",platformCount:4,trackCount:7,platformNumbers:"18—24"}
    ],
    primarySource:{title:"《北京奥运交通丛书之四——北京奥运交通建设》",publisher:"人民交通出版社",year:2010,page:97,evidence:"书中列明北京南站13座站台、24股铁轨，并分列普速场3台5线、京沪高速场6台12线、京津城际场4台7线。"},
    crossCheck:{source:"OpenStreetMap / Overpass API",license:"ODbL",queriedAt:"2026-12-19T18:08:36Z",stationElement:{type:"node",id:539260172},platformWayIds:[43045226,43045227,43045228,43045229,43045230,43045231,43045232,43045233,43045234,43045235,43045236,43045238,43045239],observation:"OSM站台对象名称中可见1—24号站台编号；多个相邻编号共用同一站台面对象。",limitation:"OSM对象数和编号仅用于核对站场编号及布局线索，不作为站台数量或股道数量的独立计算依据。"}
  },
  "AOH": {
    stationName:"上海虹桥",stationCode:"AOH",
    platformCount:16,trackCount:30,status:"provisional",verificationLevel:"待核验",
    verificationStatus:"仅有公开资料线索，尚未找到可追溯原始工程文献",
    verifiedAt:null,scopeNote:"统计范围和数字口径尚待确认；暂不作为正式统计数据。",
    provisionalNote:"16台30线为待核实参考线索，仅用于1.0.6.8界面预览，不代表已确认的当前运营规模。"
  },
  "IZQ": {
    stationName:"广州南",stationCode:"IZQ",
    platformCount:15,trackCount:28,status:"provisional",verificationLevel:"待核验",
    verificationStatus:"仅有公开资料线索，尚未找到可追溯原始工程文献",
    verifiedAt:null,scopeNote:"统计范围和数字口径尚待确认；暂不作为正式统计数据。",
    provisionalNote:"15台28线为待核实参考线索，仅用于1.0.6.8界面预览，不代表已确认的当前运营规模。"
  },
  "WHN": {
    stationName:"武汉",stationCode:"WHN",
    platformCount:11,trackCount:20,status:"provisional",verificationLevel:"待核验",
    verificationStatus:"仅有公开资料线索，尚未找到可追溯原始工程文献",
    verifiedAt:null,scopeNote:"统计范围和数字口径尚待确认；暂不作为正式统计数据。",
    provisionalNote:"11台20线为待核实参考线索，仅用于1.0.6.8界面预览，不代表已确认的当前运营规模。"
  }
};
