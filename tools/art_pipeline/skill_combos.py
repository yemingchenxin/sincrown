"""Skill choreography on Epic Fight's biped. Run from tools: python -m art_pipeline.skill_combos."""
import json
import numpy as np
from PIL import Image, ImageDraw
from .common import ASSETS, PREVIEWS, read_json, save_png, write_json
from .sin_combos import quat, rotation, STYLES, COLORS

# Turn, forward lean, squat in cm, then elevation / sweep / elbow for both arms.
POSES = {
    'guard': (10, 5, 3, 26, 12, 48, 32, -14, 40),
    'coil': (43, 15, 9, 22, 64, 85, 74, -14, 32),
    'cut': (-29, 18, 11, 94, -57, 12, 18, -69, 32),
    'back': (24, 9, 6, 116, 62, 13, 76, 24, 40),
    'reach': (-12, 16, 6, 98, 17, 8, 19, -41, 45),
    'take': (26, 3, 5, 30, -26, 104, 60, -56, 34),
    'raise': (14, -8, 2, 159, 12, 23, 36, -31, 34),
    'judge': (-9, 4, 2, 88, -9, 9, 4, -15, 10),
    'open': (0, -9, 3, 94, 79, 16, 94, -79, 16),
    'cross': (0, 12, 9, 49, -40, 70, 34, 41, 67),
    'crown': (0, -12, 2, 149, 32, 18, 149, -32, 18),
    'press': (0, 32, 16, 63, 21, 9, 63, -21, 9),
    'push': (0, 19, 8, 109, -12, 10, 109, 12, 10),
    'bow': (-8, 42, 14, 24, 62, 42, 24, -62, 42),
    'drift': (48, 24, 8, -22, 39, 24, 94, -26, 12),
    'fan': (-32, -5, 4, 38, 65, 20, 127, -45, 22),
}

# Seconds, anticipation, first beat, reversal, finisher. No gameplay displacement.
MOVES = {
    'devour_bite': (.62,'open push take bow'), 'titan_stomp': (.76,'coil crown press bow'),
    'acid_belch': (.67,'take open bow push'), 'eclipse_maw': (1.04,'bow crown open cross'),
    'heavy_slump': (.81,'guard raise press bow'), 'sloth_blink': (.49,'cross drift fan take'),
    'stasis_veil': (.78,'bow cross open push'), 'eternal_slumber': (1.16,'open crown cross press'),
    'plunder_hand': (.51,'coil reach take back'), 'midas_touch': (.59,'take raise judge reach'),
    'hoard_vortex': (.73,'back cut fan cross'), 'golden_sovereignty': (.99,'take open crown judge'),
    'thorn_kiss': (.53,'take reach fan cut'), 'silk_step': (.50,'fan drift cut back'),
    'thorn_vow': (.68,'fan cross take push'), 'crimson_theater': (.96,'drift fan crown open'),
    'pilfer_boon': (.48,'guard reach cross take'), 'chain_shatter': (.58,'coil cut back open'),
    'envy_phantom': (.54,'drift fan back cut'), 'omniscient_mimicry': (.95,'cross fan back push'),
    'blood_cleave': (.59,'coil cut back press'), 'fissure_leap': (.69,'bow raise crown press'),
    'crimson_roar': (.74,'bow cross open back'), 'cataclysm_incarnate': (1.02,'coil back crown press'),
    'imperial_verdict': (.64,'guard raise judge cut'), 'disdainful_step': (.55,'take drift raise judge'),
    'edict_of_hubris': (.77,'judge open raise push'), 'eclipse_throne': (1.12,'guard open crown judge'),
}

def frame(name, stomp=False):
    turn, lean, depth, right, sweep, bend, left, spread, fold = POSES[name]
    knee = np.degrees(np.arccos(1 - depth/75))
    joints = {'Root': quat(), 'Torso': quat(-lean*.6, -turn*.5),
              'Chest': quat(-lean*.4, -turn*.5, -turn*.12), 'Head': quat(lean*.68, turn*.8)}
    for side, sign, lift, yaw, elbow in [('R',1,right,sweep,bend), ('L',-1,left,spread,fold)]:
        up = stomp and side == 'R'
        joints['Thigh_'+side] = quat(85 if up else knee+10*sign, 0, -13*sign)
        joints['Leg_'+side] = quat(-96 if up else -2*knee)
        joints['Arm_'+side] = quat(lift, yaw)
        joints['Hand_'+side] = quat(elbow)
        joints['Tool_'+side] = quat(min(158, lift+elbow-7+lean), 0, -yaw*.38)
    return {key: dict(loc=[0,-depth/100,0] if key=='Root' else [0,0,0],rot=q,sca=[1,1,1])
            for key,q in joints.items()}


def clip(action):
    duration, beats = MOVES[action]
    frames = [frame(p, action=='titan_stomp' and i==1) for i,p in enumerate(beats.split()+['guard'])]
    times = [round(duration*t,4) for t in (0,.22,.42,.65,1)]
    return dict(format='ATTRIBUTES', animation=[dict(name=k,time=times,transform=[f[k] for f in frames])
                                               for k in frames[0]])


def preview(draw, data, x, y, tint):
    for i in range(5):
        tracks = {t['name']:t['transform'][i] for t in data['animation']}
        assert all(abs(np.linalg.norm(t['rot'])-1)<1e-5 for t in tracks.values())
        m = {k:rotation(v) for k,v in tracks.items()}
        root = np.array(tracks['Root']['loc'])+[0,.764,0]
        chest = m['Torso']@m['Chest']
        neck = root+m['Torso']@[0,.35,0]+chest@[0,.4,0]
        def point(p):
            return x+42+i*88+int(33*(p[0]*.75-p[2]*.66)), y+96-int(33*(p[1]+.16*p[2]))
        def line(points,color,width):
            draw.line([point(p) for p in points],color,width,joint='curve')
        line([root,neck],'#92aabb',8)
        line([neck,neck+chest@m['Head']@[0,.35,0]],'#edf9ff',11)
        for side,sign,color in [('L',-1,'#688498'),('R',1,tint)]:
            base = np.diag([1,-1,-1])
            hip = root+[sign*.125,0,0]
            leg = base@m['Thigh_'+side]
            knee = hip+leg@[0,.375,0]
            foot = knee+leg@m['Leg_'+side]@[0,.375,0]
            line([root,hip,knee,foot],color,4)
            arm = chest@base@m['Arm_'+side]
            shoulder = neck+chest@[sign*.375,-.12,0]
            elbow = shoulder+arm@[0,.30,0]
            wrist = elbow+arm@rotation({'rot':quat(-6)})@m['Hand_'+side]@[0,.273,0]
            line([neck,shoulder,elbow,wrist],color,4)


def build():
    out = ASSETS/'animmodels/animations/skills'
    out.mkdir(parents=True,exist_ok=True)
    sheet = Image.new('RGB',(4*450,7*106),'#0a0d10')
    draw = ImageDraw.Draw(sheet)
    actions = []
    for row,path in enumerate(STYLES):
        tree = read_json(ASSETS.parents[1]/'data/sincrown/skill_trees'/f'{path}.json')
        nodes = sorted((n for n in tree['nodes'] if n.get('slot')),key=lambda n:n['slot'])
        for col,node in enumerate(nodes):
            action = node['action']
            actions.append(action)
            data = clip(action)
            (out/f'{action}.json').write_text(json.dumps(data,separators=(',',':'),allow_nan=False)+'\n',encoding='utf8')
            x,y = col*450,row*106
            draw.rectangle((x,y,x+446,y+102),'#1a2228')
            draw.text((x+6,y+3),action,fill=COLORS[row])
            preview(draw,data,x,y,COLORS[row])
    assert len(actions)==len(MOVES) and set(actions)==set(MOVES)
    write_json(ASSETS.parents[1]/'sincrown_skill_combos.json',dict(actions=sorted(actions)))
    save_png(sheet,PREVIEWS/'skill_combos.png')


if __name__=='__main__':
    build()
