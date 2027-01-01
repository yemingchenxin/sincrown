"""Original Epic Fight biped curves. Angles are degrees; distances are in blocks."""
import json
from math import cos, sin, radians
import numpy as np
from PIL import Image, ImageDraw
from .common import ASSETS, PREVIEWS, save_png, write_json

# Item, baseline speed, swept length, stance depth, three strokes:
# (windup yaw/elevation, follow-through yaw/elevation, start/contact/recovery in ms).
STYLES = {
    'envy': ('shardblade_of_envy', 1.8, 2.12, .04, [
        (65, 32, -56, -30, 95, 210, 355), (-56, -27, 72, 40, 110, 230, 380),
        (12, 13, -10, -5, 165, 285, 520)]),
    'wrath': ('cinder_greataxe', .8, 2.32, .11, [
        (45, 85, -32, -49, 210, 390, 670), (-64, -38, 57, 53, 185, 360, 625),
        (5, 108, -12, -60, 345, 555, 980)]),
    'gluttony': ('maw_cleaver', 1.1, 2.38, .13, [
        (90, -16, -80, 10, 190, 385, 630), (-84, 14, 83, -24, 165, 355, 595),
        (78, -55, -60, 63, 255, 490, 825)]),
    'greed': ('gilded_reaper', 1.4, 2.22, .075, [
        (-81, -32, 67, 24, 155, 275, 475), (70, 15, -80, 4, 115, 255, 425),
        (-52, 69, 58, -46, 205, 365, 645)]),
    'lust': ('thorn_whipblade', 1.8, 2.65, .055, [
        (101, 5, -87, 15, 135, 285, 425), (-94, 27, 81, -41, 120, 275, 410),
        (87, -38, -95, 37, 175, 365, 625)]),
    'sloth': ('stasis_bow', 4., 1.92, .065, [
        (36, -46, -42, 36, 160, 280, 480), (-51, 18, 46, -13, 125, 260, 435),
        (8, 52, -8, -29, 225, 390, 695)]),
    'pride': ('broken_crown_blade', 2., 2.42, .045, [
        (4, 36, -8, -9, 130, 245, 405), (-71, -2, 68, 8, 125, 265, 455),
        (22, 92, -24, -45, 225, 400, 700)])}
COLORS = ['#2ad69f', '#ff5637', '#ffa943', '#ffda64', '#ff71a6', '#87b5ff', '#d3b5ff']


def quat(x=0, y=0, z=0):
    # Ry Rx Rz; the attribute reader and OpenMatrix4f each reverse the rotation once.
    a,b,c = [radians(v)/2 for v in (x,y,z)]
    u,v,w = cos(a),cos(b),cos(c)
    i,j,k = sin(a),sin(b),sin(c)
    return [round(n, 6) for n in (u*v*w+i*j*k, i*v*w+u*j*k, u*j*w-i*v*k, u*v*k-i*j*w)]


def wrist(flex, yaw, pitch, roll):
    # Undo elbow pitch before turning the edge. Apply local X before the yaw.
    a,b,c,d = quat(pitch,yaw,roll)
    x = radians(flex)/2
    u,v = cos(x),sin(x)
    return [round(n,6) for n in (u*a-v*b,u*b+v*a,u*c-v*d,u*d+v*c)]


def frame(style, yaw, lift, force, bend, depth, advance):
    paired = style in ('gluttony','wrath','pride','greed')
    lash = style == 'lust'
    turn = yaw * (.58 if paired else .36)
    shoulder = yaw - turn - (35 if paired else 13)
    elbow = 8 + bend * (55 if paired else 66)
    elevation = 88 + lift * .69 - elbow * .49
    tilt = 3 + force * 10 - lift * .09
    reach = (35 if paired else 13) + (lift * .08 if lash else 0)
    squat = depth * (.55 + .45 * force)
    knee = np.degrees(np.arccos(1 - squat/.75))
    q = {
        'Root': quat(0, -turn*.18), 'Torso': quat(-tilt*.55, -turn*.44),
        'Chest': quat(-tilt*.45, -turn*.38, -yaw*.065), 'Head': quat(tilt*.7, turn*.83),
        'Thigh_R': quat(knee-12, turn*.18, -9), 'Leg_R': quat(-2*knee),
        'Thigh_L': quat(knee+12, turn*.18, 9), 'Leg_L': quat(-2*knee),
        'Arm_R': quat(elevation, shoulder), 'Hand_R': quat(elbow),
        'Tool_R': wrist(7-elevation-elbow, -reach+(1 if paired else 6), lift+tilt, -yaw*(.72 if lash else .36)),
        'Arm_L': quat(elevation-7 if paired else 22+18*bend, shoulder+68 if paired else -28-yaw*.22),
        'Hand_L': quat(elbow+8 if paired else 64-30*force), 'Tool_L': quat(0)}
    return {joint: {'loc':[0,round(-squat,5),-advance] if joint=='Root' else [0,0,0],
                    'rot':rot, 'sca':[1,1,1]} for joint,rot in q.items()}


def clip(style, step, stroke, depth):
    y0,h0,y1,h1,a,b,r = stroke
    stride = (.24 if step == 3 else .115) * (1.4 if abs(y0)<20 else 1)
    # Guard, anticipation, acceleration, central contact, follow-through, braking, guard.
    times = [0, a*.65, a, (a+b)/2, b, b+(r-b)*.37, r, r+165]
    poses = [(18,12,.2,.8,0),(y0*.92,h0*.94,.28,1,0),(y0*.68,h0*.67,.5,.65,.18),
             (0,0,1,0,.82),(y1*.76,h1*.72,.9,.14,1),(y1,h1,.65,.36,1),
             (y1*.45,h1*.52,.36,.65,1),(18,12,.2,.8,1)]
    frames = [frame(style,y,h,f,e,depth,round(stride*s,5)) for y,h,f,e,s in poses]
    return {'format':'ATTRIBUTES', 'animation':[
        {'name':joint,'time':[t/1000 for t in times],'transform':[fr[joint] for fr in frames]}
        for joint in frames[0]]}


def rotation(track):
    w,x,y,z = track['rot']
    v = np.array([x,y,z])
    skew = np.cross(np.eye(3),v)
    return np.eye(3)+2*(w*skew+skew@skew)


def preview(draw, data, x, y, tint):
    # Forward kinematics from exported local quaternions; oblique view facing right.
    def project(p):
        return x + int((p[0]*.65-p[2]*.76)*30), y - int((p[1]+p[2]*.13)*30)
    def line(a,b,col,width):
        draw.line([project(a),project(b)],fill=col,width=width)
    arc=[]
    for i in range(1,6):
        f={tr['name']:tr['transform'][i] for tr in data['animation']}
        m={name:rotation(tr) for name,tr in f.items()}
        root=np.array(f['Root']['loc'])+[0,.76,0]
        spine=m['Root']@m['Torso']
        chest=spine@m['Chest']
        neck=root+spine@[0,.35,0]+chest@[0,.40,0]
        for side,sign in [('L',-1),('R',1)]:
            base=np.diag([1,-1,-1])
            arm=chest@base@m['Arm_'+side]
            shoulder=neck+chest@[sign*.375,-.12,0]
            elbow=shoulder+arm@[0,.30,0]
            hand=arm@rotation({'rot':quat(-6)})@m['Hand_'+side]
            grip=elbow+hand@[0,.273,0]
            if side=='R':
                tip=grip+hand@base@m['Tool_R']@[0,0,-1.15]
                arc.append(project(tip))
            if i!=3: continue
            hip=root+m['Root']@[sign*.125,0,0]
            leg=m['Root']@base@m['Thigh_'+side]
            knee=hip+leg@[0,.375,0]
            foot=knee+leg@m['Leg_'+side]@[0,.375,0]
            color='#7593a7' if side=='L' else '#deedf4'
            for a,b in ((hip,knee),(knee,foot),(shoulder,elbow),(elbow,grip),(neck,shoulder)):
                line(a,b,color,4)
            if side=='R': line(grip,tip,tint,3)
        if i==3:
            line(root,neck,'#a0b2bf',8)
            line(neck,neck+chest@m['Head']@[0,.4,0],'#e4edf3',10)
    draw.line(arc,fill=tint,width=1)
    for j,(u,v) in enumerate(arc):
        draw.ellipse((u-1,v-1,u+1,v+1),fill='white' if j==2 else tint)


def build():
    out=ASSETS/'animmodels/animations/combat'
    out.mkdir(parents=True,exist_ok=True)
    manifest=[]
    sheet=Image.new('RGB',(800,7*128),'#0a0d10')
    draw=ImageDraw.Draw(sheet)
    for row,(style,(item,speed,length,depth,moves)) in enumerate(STYLES.items()):
        strikes=[]
        color=COLORS[row]
        draw.text((10,row*128+55),style.upper(),fill=color)
        for step,stroke in enumerate(moves,1):
            name=f'{style}_{step}'
            a,b,r=stroke[-3:]
            data=clip(style,step,stroke,depth)
            assert 0<a<b<r and len(data['animation'])==14
            for tr in data['animation']:
                assert all(abs(np.linalg.norm(k['rot'])-1)<1e-5 for k in tr['transform'])
            (out/(name+'.json')).write_text(json.dumps(data,separators=(',',':'),allow_nan=False)+'\n',encoding='utf8')
            strikes.append(dict(name=name,start=a/1000,contact=b/1000,recovery=r/1000,speed=speed,reach=length))
            x=100+(step-1)*230
            draw.rectangle((x,row*128+3,x+224,row*128+123),fill='#1a2228')
            draw.text((x+6,row*128+8),f'{step}   {a}-{b} ms',fill=color)
            preview(draw,data,x+95,row*128+103,color)
        manifest.append(dict(item=item,strikes=strikes))
    write_json(ASSETS.parents[1]/'sincrown_combos.json',dict(chains=manifest))
    save_png(sheet,PREVIEWS/'sin_combos.png')


if __name__=='__main__':
    build()
