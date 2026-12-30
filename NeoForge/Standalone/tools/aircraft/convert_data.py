"""How the parts of each AI-Made model are called in the game."""
import numpy as np

SIDES = (('l', '-1', -1), ('r', '1', 1))
RADAR, SPEED, HORIZON, STORES, GEAR = (28, 448, 68, 488), (96, 448, 136, 488), (136, 448, 176, 488), (176, 448, 216, 488), (216, 448, 256, 488)      # pages of the live panel
WIDE = (16, 448, 80, 488)


def ukraine(skin):
    """The green of the MiG becomes the blue grey of the Ukrainian scheme."""
    c = skin[..., :3].astype(float); g = (c[..., 1] > c[..., 0]*1.07) & (c[..., 1] > c[..., 2]*1.03) & (c.max(-1) < 215) & (c.max(-1) > 40); l = c.mean(-1, keepdims=True)
    skin[..., :3] = np.where(g[..., None], np.clip(l*(.80, .97, 1.17), 0, 255), c).astype(np.uint8); return skin


def steppe(skin):
    """The grey of the Su-24 turns to the lighter blue grey of the Ukrainian scheme."""
    c = skin[..., :3].astype(float); g = (c[..., 2]-c[..., 0] > 3) & (c[..., 2]-c[..., 0] < 34) & (c.max(-1) < 205) & (c.max(-1) > 66); l = c.mean(-1, keepdims=True)
    skin[..., :3] = np.where(g[..., None], np.clip(l*(.84, 1.03, 1.24), 0, 255), c).astype(np.uint8); return skin


def craft(model, cut, jets, pylon, screens, shift=0, mid='move_fb_flex_', **more):
    """Everything the airframes share. cut is the half span where the outer wing breaks off, jets the exhaust axis and the plane the flame starts from."""
    bones = dict(canopy='move_fb_canopy', gear_nose='move_gear_0', wheel_nose='move_fb_bogie_0', gear_door_nose1='move_fb_door_0_0_-1', gear_door_nose2='move_fb_door_0_0_1', airbrake='move_fb_brake_upper', hook='move_fb_hook', rudder='move_fb_rudder_r', fin='pilot_fin_base',
                 stick='move_fb_stick_r', stick_front='move_fb_stick_r', stick_rear='move_fb_stick_rear_r', stick_pilot='move_fb_stick_l', throttle='move_fb_power_l', throttle_front='move_fb_power_l', throttle_rear='move_fb_power_rear_l', gear_lever='move_fb_selector_0')
    meshes = dict(fuselage='airframe', forebody='airframe', centre='airframe', centre_body='airframe', tail_body='airframe', spine='pilot_spine', gear_leg_nose='move_fb_strut_0', wheel_nose='move_fb_wheel_0', fin='pilot_fin_r', fin_detail='fin_sensor_r', rudder='rudder_skin_r', nacelle='aft_fairing_l', nozzle='pilot_rim_l')
    cuts, extra, parents = {}, [], {'fin_sensor_r': 'pilot_fin_r'}
    for p in ('pedal_', 'pedal_l', 'pedal_r', 'pedal_front_', 'pedal_rear_', 'pedal_pilot_', 'pedal_operator_'):
        for a, b in (('L', 'l'), ('R', 'r')): bones[p+a] = f"move_fb_pedal_{p[6:].strip('_') or 'main'}_{b}"
    for s, k, x in SIDES:
        bones |= {f'nozzle_{s}': f'move_fb_nozzle_{s}', f'wing_{s}': f'move_fb_flex_{s}', f'slat_{s}': f'move_fb_slat_0_{s}', f'slat_out_{s}': f'move_fb_slat_1_{s}', f'flap_{s}': f'move_fb_flap_{s}', f'aileron_{s}': f'move_fb_ail_{s}', f'flaperon_{s}': f'move_fb_ail_{s}', f'elevon_in_{s}': f'move_fb_flap_{s}', f'elevon_out_{s}': f'move_fb_ail_{s}', f'flap_out_{s}': f'move_fb_ail_{s}',
                  f'rudder_{s}': f'move_fb_rudder_{s}', f'stabilator_{s}': f'move_fb_tail_{s}', f'canard_{s}': f'move_fb_canard_{s}', f'wing_fold_{s}': f'move_fb_fold_{s}', f'gear_{s}': f'move_gear_{k}', f'wheel_{s}': f'move_fb_bogie_{k}', f'gear_door_{s}': f'move_fb_door_{k}_0_-1', f'gear_door_{s}1': f'move_fb_door_{k}_0_-1', f'gear_door_{s}2': f'move_fb_door_{k}_0_1'}
        meshes |= {f'intake_{s}': f'pilot_intake_{s}', f'gear_fairing_{s}': f'pilot_fairing_{s}', f'nacelle_{s}': f'aft_fairing_{s}', f'nozzle_{s}': f'pilot_rim_{s}', f'fin_{s}': f'pilot_fin_{s}', f'fin_aerial_{s}': f'fin_sensor_{s}', f'ventral_fin_{s}': f'strake_{s}', f'ventral_{s}': f'strake_{s}', f'gear_leg_{s}': f'move_fb_strut_{k}', f'wheel_{s}': f'move_fb_wheel_{k}', f'nav_light_{s}': f'nav_lens_{s}', f'wing_glove_{s}': 'airframe',
                   f'wing_{s}': f'wing_skin_{s}', f'wing_fold_{s}': f'fold_skin_{s}', f'slat_{s}': f'slat_skin_{s}', f'slat_out_{s}': f'slat_out_skin_{s}', f'flap_{s}': f'flap_skin_{s}', f'aileron_{s}': f'aileron_skin_{s}', f'flaperon_{s}': f'aileron_skin_{s}', f'elevon_in_{s}': f'flap_skin_{s}', f'elevon_out_{s}': f'aileron_skin_{s}', f'flap_out_{s}': f'aileron_skin_{s}', f'rudder_{s}': f'rudder_skin_{s}', f'stabilator_{s}': f'tail_skin_{s}', f'canard_{s}': f'canard_skin_{s}'}
        extra += [(f'move_fb_break_{s}', f'{mid}{s}', (0, 0, 0)), (f'move_fb_tip_{s}', f'move_fb_break_{s}', (0, 0, 0))]; parents |= {f'nav_lens_{s}': f'move_fb_tip_{s}', f'fin_sensor_{s}': f'pilot_fin_{s}', f'move_fb_rudder_{s}': f'pilot_fin_{s}'}
        if jets[0] or s == 'l': extra.append((f'move_fb_jet_{s}', '', (x*jets[0], *jets[1:])))
        # a surface that crosses the break line loses its outer part together with the panel
        for name, bone in more.get('across', dict(wing=None)).items(): cuts[f'{name}_{s}'] = (x*cut, f'move_fb_break_{name}_{s}' if bone else f'break_skin_{s}', bone+s if bone else f'move_fb_break_{s}')
    spec = dict(model=model, shift=shift, bones=bones, meshes=meshes, cuts=cuts, extra=extra, parents=parents, screens=screens, motions=dict(gear_up='gear', canopy_open='hood', flaps_down='flaps', airbrake='brake'),
                donors={'move_fb_scar*': None, 'move_fb_breakcap*': None, 'move_boarding_*': None, 'move_fb_pylon_*': pylon, 'move_fb_lenses': None}, donor_parents={}, liveries={})
    return spec


def mig():
    s = craft('MiG-29', 4.87, (.9, 1.58, 5.9), (150, 150, 152, 150), dict(screen_hdd=RADAR)); s['bones'] |= dict(brake_up='move_fb_brake_upper', brake_down='move_fb_brake_lower'); s['liveries'] = dict(mig_29_ua=ukraine); return s


def fencer():
    s = craft('Su-24M', 6.80, (.62, 2.62, 10.10), (150, 128, 137, 148), dict(screen_tv=STORES, screen_radar=WIDE), mid='move_fb_sweep_', across=dict(wing=None, slat='move_fb_slat_0_', flap_out='move_fb_ail_'))
    b, at = s['bones'], (2.56, 3.0, 1.44); b |= dict(canopy_r='move_fb_canopy', canopy_l='move_fb_canopy_right', stick_l='move_fb_stick_l', stick_r='move_fb_stick_r')
    for q, k, x in SIDES:
        p = (x*at[0], *at[1:]); s['extra'] += [(f'move_fb_flex_{q}', '', p), (f'move_fb_span_{q}', f'move_fb_flex_{q}', p)]; b |= {f'wing_{q}': f'move_fb_sweep_{q}', f'airbrake_{q}': f'move_fb_brake_lower_{q}', f'spoiler_{q}1': f'move_fb_spoiler_0_{q}', f'spoiler_{q}2': f'move_fb_spoiler_1_{q}'}; s['parents'][f'move_fb_sweep_{q}'] = f'move_fb_span_{q}'
        s['extra'] += [(f'move_fb_{n}_{q}', f'move_fb_flex_{q}', (x*u, v, w)) for n, u, v, w in (('inner', 2.2100, 2.14, .70), ('outer', 5.60, 2.28, 2.74), ('mid', 4.10, 2.44, 2.62))]
    s['donors']['detail_drag_chute'] = None; s['donor_parents'] = dict(su24m=''); s['liveries'] = dict(su_24m_ua=steppe); return s


def flanker(model, screens, shift, **more):
    top = more.pop('axis', 2.03); return craft(model, 5.875, (1.22, top, more.pop('lip')-.30), more.pop('pylon'), screens, shift, **more)


def su30():
    return flanker('Su-30SM', dict(screen_front_l=SPEED, screen_front_c=HORIZON, screen_front_r=RADAR, screen_rear_l=SPEED, screen_rear_c=RADAR, screen_rear_r=STORES), .60, lip=9.38, pylon=(150, 84, 86, 92), across=dict(wing=None, slat='move_fb_slat_0_'))


def su33():
    s = flanker('Su-33', dict(screen_hdd=RADAR), .60, lip=9.32, pylon=(150, 146, 164, 178), mid='move_fb_fold_', across=dict(wing_fold=None, slat_out='move_fb_slat_1_', aileron='move_fb_ail_')); return s


def su34():
    s = flanker('Su-34', dict(screen_1=SPEED, screen_2=HORIZON, screen_3=RADAR, screen_4=STORES, screen_5=GEAR), 1.15, lip=9.93, axis=2.28, pylon=(150, 82, 81, 94), across=dict(wing=None, slat='move_fb_slat_0_'))
    b = s['bones']; b |= dict(ladder='move_fb_canopy', ladder_low='move_fb_canopy_right', stick_operator='move_fb_stick_r'); s['motions'] = dict(gear_up='gear', flaps_down='flaps', ladder_down='hood'); s['extra'].append(('move_boarding_0', '', (0, 1.79, -1.55))); del s['donors']['move_boarding_*']
    for q, k, x in SIDES: b[f'bogie_{q}'] = f'move_fb_bogie_{k}'; del b[f'wheel_{q}']; s['meshes'][f'wheel_rear_{q}'] = f'move_fb_wheel_rear_{k}'
    return s


def rafale():
    s = craft('Rafale-C', 4.2, (.73, 2.02, 6.12), (150, 142, 148, 148), dict(screen_hld=RADAR, screen_left=SPEED, screen_right=STORES), across=dict(wing=None, slat='move_fb_slat_0_', elevon_out='move_fb_ail_')); s['donors']['move_fb_tip_rail_*'] = (150, 142, 148, 148)
    s['donor_parents'] = {f'move_fb_midwing_{q}': f'move_fb_flex_{q}' for q, _, _ in SIDES}; return s


def falcon():
    s = craft('F-16C', 3.8, (0, 1.93, 6.66), (150, 118, 122, 126), dict(screen_mfd_left=RADAR, screen_mfd_right=STORES, screen_ded=(216, 456, 256, 472)), across=dict(wing=None, slat='move_fb_slat_0_')); b = s['bones']; b |= dict(nozzle='move_fb_nozzle_l', gear_nose_fork='move_fb_bogie_0'); del b['wheel_nose']; s['pivots'] = dict(move_fb_canopy=(0, 2.95, -2.5))      # closer to the rear arch, so the hood does not float
    for q, k, x in SIDES: b |= {f'airbrake_up_{q}': f'move_fb_brake_upper_{q}', f'airbrake_low_{q}': f'move_fb_brake_lower_{q}'}
    s['donors']['move_fb_tip_rail_*'] = (150, 118, 122, 126); return s


def raptor():
    s = craft('F-22', 5.55, (.738, 1.904, 6.982), None, dict(screen_pmfd=RADAR, screen_smfd_left=SPEED, screen_smfd_right=STORES, screen_smfd_low=HORIZON, screen_ufd_left=(216, 456, 256, 472), screen_ufd_right=(216, 456, 256, 472))); b = s['bones']; b |= dict(bay_door_l2='move_bay_1_l', bay_door_l1='move_bay_1_r', bay_door_r1='move_bay_2_l', bay_door_r2='move_bay_2_r')
    for q, _, _ in SIDES: del b[f'nozzle_{q}']; s['meshes'][f'nozzle_{q}'] = f'rim_{q}'; s['parents'][f'rim_{q}'] = f'move_fb_jet_{q}'
    s['motions']['bays_open'] = 'bay'; del s['donors']['move_fb_pylon_*']; return s


def station(model, bones, meshes, shared, extra=(), **more):
    """A ground vehicle: hull, turret, guns or cells, search antenna, wheels."""
    levers = ('steering_wheel', 'gear_lever', 'park_brake', 'control_grip', 'pedal_clutch', 'pedal_brake', 'pedal_gas', 'steer_l', 'steer_r')
    return dict(model=model, shift=0, bones=dict(turret='turret', radar='antenna', radar_fold='antenna_fold')|{n: 'ctl_'+n for n in levers}|bones, meshes=meshes, cuts={}, extra=list(extra), parents={}, motions={}, donors={}, donor_parents={}, liveries={}, shared=shared)|dict(screens=dict(screen_1=(0, 0, 96, 68), screen_2=(96, 0, 192, 68)))|more


def pantsir():
    b, m = dict(optic_head='tracker', door_l='door', cab_hatch=None, crew_door_l='crew_l', crew_door_r='crew_r', steps_l='steps_l', steps_r='steps_r', whip_l='whip_l', whip_r='whip_r'), dict(crew_door_l='crew_skin_l', crew_door_r='crew_skin_r', steps_l='steps_skin_l', steps_r='steps_skin_r', crew_rail_l='hull', crew_rail_r='hull', whip_l='whip_skin_l', whip_r='whip_skin_r')
    # tubes are emptied from the outer upper pair inwards, right side first
    for s, S, k in (('r', 'R', 0), ('l', 'L', 1)):
        b |= {f'barrel_{s}': f'guns_{s}', f'gun_tube_{s}0': f'gun_{s}0', f'gun_tube_{s}1': f'gun_{s}1', f'jack_f{s}': f'jack_0_{s}', f'jack_r{s}': f'jack_1_{s}'}; m |= {f'jack_f{s}': f'foot_0_{s}', f'jack_r{s}': f'foot_1_{s}', f'jack_f{s}_case': 'hull', f'jack_r{s}_case': 'hull'}
        for i in range(4): b[f'wheel{S}{i}'] = f'wheel_{i}_{s}'; m[f'wheel{S}{i}'] = f'tyre_{i}_{s}'
        for i, n in enumerate((6, 5, 4, 3, 2, 1)): b[f'missile_{s}{n}'] = f'cap_{2*i+k}'; m[f'missile_{s}{n}'] = f'tube_{2*i+k}'
    for n in ('frame', 'axles', 'tanks', 'tail', 'spare_wheel', 'spare_rack', 'cab', 'cab_detail', 'cab_hatch_ring', 'cab_hatch', 'bumper', 'door_r', 'fender', 'body', 'race', 'behind_cab', 'ladders', 'side_frames'): m[n] = 'hull'
    for n in ('turret_ring', 'turret_shell', 'fire_radar', 'fire_radar_small', 'optic_base', 'turret_rear'): m[n] = 'turret_skin'
    for n in ('gun_body', 'gun_jacket0', 'gun_jacket1', 'gun_barrel0', 'gun_barrel1', 'cradle'): m[n] = '@'      # both sides move on their own, every barrel recoils
    m |= dict(door_l='door_skin', optic_head='tracker_skin', radar_mast='antenna_skin', radar_panel='antenna_panel', iff_strip='antenna_panel')
    return station('Pantsir-S2', b, m, (), mouths=12, screens=dict(screen_1=(0, 0, 96, 68), screen_2=(96, 0, 192, 68), screen_op1=(0, 256, 168, 370), screen_op2=(168, 256, 336, 370), screen_op3=(336, 256, 504, 370)), **{'raise': {f'foot_{i}_{s}': (.75, 1.13) for i in (0, 1) for s in 'lr'}})


def tor():
    b, m = dict(driver_hatch='door', commander_hatch='hatch_r', cell_door_l='cell_l', cell_door_r='cell_r', link=None, trackL=None, trackR=None), dict(wheel='@', trackL='belt_l', trackR='belt_r', driver_hatch='door_skin', commander_hatch='hatch_skin_r', cell_door_l='cell_skin_l', cell_door_r='cell_skin_r', radar_mast='antenna_skin')
    for S, s in (('L', 'l'), ('R', 'r')):
        for i in range(9): b[f'wheel{S}{i}'] = f'wheel_{i}_{s}'
    for k in range(16): n = (0 if k % 2 else 8)+k//8*4+k//2 % 4+1; b[f'missile_{n}'] = f'cap_{k}'; m[f'missile_{n}'] = f'tube_{k}'      # the front pair of the inner row leaves last
    for n in ('hull', 'front_detail', 'rear_detail', 'fenders', 'locker_l0', 'locker_l1', 'locker_r0', 'locker_r1', 'driver_hatch_ring', 'commander_hatch_ring'): m[n] = 'hull'
    return station('Tor-M2', b, m, (), belt=True, screens=dict(screen_1=(0, 0, 96, 68), screen_2=(96, 0, 192, 68), screen_op1=(0, 256, 168, 370), screen_op2=(168, 256, 336, 370), screen_op3=(336, 256, 504, 370)))


GREEN, AMBER, RED_ = 0x86e53a, 0xffa030, 0xff4a3c
# dials: position from the left (a share of the width below one, from the right above 100), from the top, radius, in pixels of the panel
PANELS = dict(
    pantsir=dict(mesh='inner_cabin_front', at=(-9, 34.3, -69.2), dials=[(.29, 8.5, 6.6), (.71, 8.5, 6.6), (4.4, 5, 2.9), (4.4, 11.6, 2.9), (.5, 5, 2.9), (.5, 11.6, 2.9), (104.4, 5, 2.9), (104.4, 11.6, 2.9)], row=(16, 18), lamps=[(8, 1, AMBER), (17, 1, RED_), (26, 1, GREEN), (36, 1, GREEN), (16, 16, GREEN), (27, 16, AMBER)]),
    tor=dict(mesh='inner_controls', at=(-10, 22.6, -64.4), dials=[(.24, 9, 6.6), (.76, 9, 6.6), (17.9, 4.4, 2.9), (17.9, 11.4, 2.9), (25.1, 4.4, 2.9), (25.1, 11.4, 2.9)], row=(16, 18), keep=20, lamps=[(3, 16, GREEN), (6, 16, GREEN), (9, 16, AMBER), (12, 16, RED_)]))
STATIONS = dict(pantsir_s1=pantsir()|dict(cluster=PANELS['pantsir']), tor_m2=tor()|dict(cluster=PANELS['tor']))
AIRCRAFT = dict(mig_29=mig(), su_24m=fencer(), su_30=su30(), su_33=su33(), su_34=su34(), rafale_c=rafale(), f16c=falcon(), f22=raptor())
