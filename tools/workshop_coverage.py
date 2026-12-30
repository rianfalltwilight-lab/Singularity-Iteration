#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Join WorkshopRegistryGameTests output with the built jar and the client routes.

Run from the repository root with Python 3.10+ and assertions enabled.
Arguments are the dedicated server log, built mod jar and destination CSV.
"""
from pathlib import Path as P
from zipfile import ZipFile
import collections as c
import csv
import json
import re
import sys

if __name__ != '__main__':
    raise SystemExit("Run this audit as a script")
if not __debug__ or len(sys.argv) != 4:
    raise SystemExit("python tools/workshop_coverage.py SERVER.log MOD.jar OUTPUT.csv")

logfile, artifact, dest = map(P, sys.argv[1:])
if dest.suffix.lower() != '.csv':
    raise SystemExit("Expected a .csv destination")
j=P('src/main/java/com/miophas/singularity_iteration/common')
def read(p):
    return p.read_text('utf8')
manager=read(j/'client/machine/MachineSoundManager.java')
def paths(text):
    return set(re.findall(r'"(\w+/[\w/]+)"',text))
loops=paths(manager[manager.index('static {'):manager.index('silent("solar')])
silent=paths(manager[manager.index('silent("solar'):manager.index('private static Profile p(')])
std={'producer/block_'+s for s in ['powder_elc','powder_advanced_elc','compressor_elc','compressor_advanced_elc','extractor_elc','furnace_elc']}
known=std|loops
log=read(logfile)
types,count,raw=re.search(r'\[workshop_registry\] types=(\d+) paths=(\d+) byPath=(.*)',log).groups()
live=json.loads(raw)
be=set(live)
assert int(count)==len(be) and known<=be and silent<=be and not known&silent
z=ZipFile(artifact)
labels=json.loads(z.read('assets/mio_icif/lang/zh_cn.json'))
def nm(k):
    return labels.get('block.mio_icif.'+k.replace('/','.'),labels.get('block.mio_icif.'+k,k))
# Grouping also acts as an explicit allow-list for intentionally passive parts.
groups=[
('运动模型',[
 ('打粉与滑行','powder_elc powder_advanced_elc'),
 ('压缩与蓄压','compressor_elc compressor_advanced_elc'),
 ('轧制、切割和挤压','metal_former metal_former_advanced'),
 ('离心与加热','centrifuge_elc'),
 ('发动机负荷','diesel_generator semifluid_generator advanced_semifluid_generator')]),
('生产与输送',[
 ('矿石与机械加工','washer_elc extractor_elc lathe block_cutter recycler_elc batch_crafter'),
 ('炉体','furnace_elc induction_elc blast_furnace blast_furnace_advanced blast_furnace_elc'),
 ('蒸汽与冷却','steam_generator steam_kinetic_generator steam_repressurizer condenser steam_tunnel lapis_reactor_coolant_injector redstone_reactor_coolant_injector'),
 ('流体与化工','pump_elc canner_elc electrolyzer_elc fermenter_elc oil_refinery_elc solar_distiller barrel'),
 ('物流与分配','fluid_distributor_elc weighted_fluid_distributor_elc fluid_regulator_elc sorter_elc item_buffer_elc'),
 ('采集、建造与农业','miner_elc advanced_miner_elc oil_rig_panel blueprint_builder terra_elc matron_elc harvest_elc'),
 ('物质与复制','matter_elc large_fabricator_core molecular_transformer neutron_polymerizer scanner_elc pattern_storage replicator_elc'),
 ('专用设备','chunk_loader magnetizer quantum_modification_station teleporter_elc tesla'),
 ('热能、动能','heat_generator_elc solid_heat_generator fluid_heat_generator heat_source_fluid rt_heat_generator kinetic_generator_elc stirling_kinetic_generator water_kinetic_generator wind_kinetic_generator'),
 ('发电与传动','thermal_generator geo_generator stirling_generator advanced_stirling_generator water_generator wind_generator kinetic_generator turbo_kinetic_generator twin_turbo_kinetic_generator'),
 ('核能与特种发电','nuclear_reactor_generator rt_generator geomagnetic_generator drop_generator advanced_drop_generator experience_generator advanced_experience_generator quantum_generator'),
 ('高阶光伏','photon_resonance_solar_generator ultimate_photon_resonance_solar_generator quantum_solar_panel'),
 ('配电','transformer_lv_mv transformer_mv_hv transformer_hv_ev transformer_ev_sc transformer_iv_luv transformer_luv_zpmv wireless_power_transmission_node'),
 ('充电','batbox_charger cesu_charger mfe_charger mfsu_charger lesu_charger eesu_charger')]),
('终端与防御',[
 ('终端底鸣','energy_terminal'),
 ('武装与防御','armory laser_defense_tower sky_patrol_laser_tower')]),
('无常驻循环',[
 ('光伏','solar_generator advanced_solar_panel hybrid_solar_panel ultimate_hybrid_solar_panel mets_advanced_solar_generator'),
 ('特殊电源','unlimit_generator creative_generator'),
 ('控制导线','eu_detector_cable eu_splitter_cable')]),
('特种设备与配套',[
 ('蒸汽与主控','steam_turbine steam_reactor fusion_controller'),
 ('手动与输送','manual_kinetic_generator item_distributor_elc'),
 ('蒸汽与聚变端口','steam_tunnel_fluid_port steam_tunnel_power_port fusion_fuel_port fusion_mitigation_port fusion_power_port'),
 ('反应堆与爆炸物','reactor_access_hatch reactor_fluid_port reactor_chamber steam_reactor_chamber reactor_nuke'),
 ('石油钻机配套','oil_rig_core dimension_oil_rig_core oil_rig_base oil_rig_input oil_rig_output'),
 ('储电与并网','bat_box cesu mfe mfsu lesu eesu energy_converter checker'),
 ('大型储电','gesu_core gesu_input_iv gesu_output_iv gesu_output_luv gesu_induction_port tesu_controller tesu_input tesu_output tesu_induction_port tesu_relay tesu_wireless_port'),
 ('电网保护','eu_breaker_cable eu_fuse_cable'),
 ('线缆','tin_cable tin_cable_1 cable cable_o gold_cable gold_cable_1 gold_cable_2 iron_cable iron_cable_1 iron_cable_2 iron_cable_3 glass_cable superconducting_cable'),
 ('管道','pipe_item pipe_item_input pipe_ejector pipe_water pipe_water_extract fluid_pipe_bronze fluid_pipe_steel'),
 ('大型物质生成机配套','large_fabricator_input_iv large_fabricator_scrap large_fabricator_tank'),
 ('机库与接口','armor_showcase armory_hangar material_interface infinite_material_interface'),
 ('工作台与交易','industrial_workbench future_elc trade_box trade_box_advanced trade_terminal'),
 ('农业及建造','stick stick_upgraded resin_collector construction_foam'),
 ('仓储与储罐','wood_storage iron_storage bronze_storage adviron_storage titanium_storage iridium_storage iron_tank bronze_tank adviron_tank titanium_tank iridium_tank')])]
index={k.split('/')[-1].removeprefix('block_'):k for k in be}

events={k:v for k,v in re.findall(r'(LOOP_\w+) = sound\("([^"]+)"\)',read(j/'registry/mio_icif_sounds.java'))}
regular={}
for statement in re.findall(r'\bmap\((.*?)\);',manager,re.S):
 e=re.search(r'mio_icif_sounds\.(LOOP_\w+)',statement)
 if e:
  for k in paths(statement):regular[k]=events[e[1]]
for w,e in zip('powder_elc powder_advanced_elc compressor_elc compressor_advanced_elc extractor_elc furnace_elc'.split(),'macerator macerator compressor compressor extractor electric_furnace'.split()):regular[index[w]]='machine.loop.'+e
assert set(regular)==known,(set(regular)-known,known-set(regular))
bank=json.loads(z.read('assets/mio_icif/sounds.json'))
assert set(regular.values())<=bank.keys()
spec={}
def put(words,policy,source,evt=None):
 for w in words.split():
  k=index[w]
  assert k not in spec
  spec[k]=(policy, source,evt or regular[k])
put('powder_elc','专用工况','工作、停机与堵料','machine.macerator.near + group')
put('powder_advanced_elc','专用工况','转速、咬料、保速、停机原因','machine.macerator.rotor + grind')
put('compressor_elc compressor_advanced_elc','专用工况','压制、冲程，液压型另有泵与蓄压','machine.workshop.press + stroke')
put('metal_former metal_former_advanced','专用工况','成型模式、实际工作与中断','machine.workshop.roll / cut / extrude')
put('centrifuge_elc','专用工况','转速、加热、分离','machine.workshop.heater + spindle + separate')
put('diesel_generator semifluid_generator advanced_semifluid_generator','专用工况','转速、温度、负荷与实际输出','machine.workshop.casing + combustion + fan')
put('steam_turbine','专用工况','流量、排汽比例与冷凝接收','machine.loop.steam_turbine + machine.workshop.exhaust + machine.workshop.horizon_vent')
put('condenser','专用工况','实际扣汽速率、批次交水与停流','machine.loop.fluid + machine.workshop.horizon_cool')
put('steam_reactor','专用工况','反应堆工况与本周期实际产汽','machine.loop.reactor')
put('fusion_controller','专用工况','等离子体状态、温度与 H 模','machine.workshop.plasma')
put('furnace_elc induction_elc steam_generator','专用工况','实际加热、生产与温度')
put(' '.join(w for w in index if w.startswith('transformer_')),'专用工况','十刻内两侧实际电量，16 档')
put('sorter_elc item_buffer_elc item_distributor_elc','动作驱动循环','成功转移物品后短暂保持','machine.workshop.belt')
put('fluid_distributor_elc weighted_fluid_distributor_elc fluid_regulator_elc','动作驱动循环','实际过液，按调节周期保持')
put('barrel','动作驱动循环','发酵进行中')
put('quantum_generator rt_generator','动作驱动循环','实际入账电量')
put('rt_heat_generator solid_heat_generator fluid_heat_generator heat_source_fluid heat_generator_elc','动作驱动循环','实际产热或交付热量')
put('kinetic_generator turbo_kinetic_generator twin_turbo_kinetic_generator','动作驱动循环','动能转电，有实际产出')
put('pattern_storage','动作短声','实际写入、删除、清空或写晶体','machine.workshop.index')
put('manual_kinetic_generator','动作短声','成功向下游送出动能','machine.workshop.crank')
put('energy_terminal','空间循环','终端激活','terminal.ambient')
put('armory laser_defense_tower sky_patrol_laser_tower','独立事件','沿用武装或开火动作','独立事件')
out=[]
for cat,topics in groups:
 for topic,words in topics:
  for w in words.split():
   k=index[w]
   default=('空间循环','现有运行标识，按距离、遮挡和机组合并', regular[k]) if k in regular else ('无常驻循环','保留已有交互和安全事件，不单独叠加声源','')
   policy,signal,evt=spec.get(k,default)
   out.append([nm(k),k,topic,policy,signal,evt,' / '.join(live[k])])
assert len(out)==len(set(r[1] for r in out))==len(be)
assert len(set(t for v in live.values() for t in v))==int(types)
assert all(r[0]!=r[1] for r in out), [r[1] for r in out if r[0]==r[1]]
for r in out:
    if r[5]:
        for ev in re.findall(r'machine\.[\w.]+|terminal\.ambient', r[5]):
            assert ev in bank, ev
z.close()
with dest.open('w',encoding='utf-8-sig',newline='') as f:
 wr=csv.writer(f);wr.writerow(['名称','方块路径','类别','策略','触发依据','代表声音或声层','实体类型']);wr.writerows(out)
print(types,count,sum(map(len,live.values())),len(known),c.Counter(r[3] for r in out))
