"""Render the exported skill tracks at half speed: python -m art_pipeline.skill_reel."""
import numpy as np
from PIL import Image, ImageDraw, ImageFont
from .common import ASSETS, PREVIEWS, read_json
from .sin_combos import STYLES, COLORS, rotation, quat


def sample(track,t):
    times=track['time']
    # Blend only during the preview reset, after every cast has finished.
    if t>1.20:
        times=[1.20,1.40]
        track=dict(transform=[track['transform'][-1],track['transform'][0]])
    i=min(len(times)-2,max(0,np.searchsorted(times,t)-1))
    u=min(1,(t-times[i])/(times[i+1]-times[i]))
    a,b=track['transform'][i:i+2]
    q,r=np.array(a['rot']),np.array(b['rot'])
    if q@r<0: r=-r
    v=q*(1-u)+r*u
    return rotation({'rot':v/np.linalg.norm(v)}),np.array(a['loc'])*(1-u)+np.array(b['loc'])*u


def pose(d,tracks,t,x,y,color):
    m={}
    for tr in tracks:
        m[tr['name']],offset=sample(tr,t)
        if tr['name']=='Root': root=offset+[0,.764,0]
    chest=m['Torso']@m['Chest']
    neck=root+m['Torso']@[0,.35,0]+chest@[0,.4,0]
    def pt(v): return (x+round(45*(.78*v[0]-.63*v[2])),y-round(45*(v[1]+.13*v[2])))
    def limb(points,c,w):
        d.line(list(map(pt,points)),c,w,joint='curve')
        for p in points:
            a,b=pt(p)
            d.ellipse((a-w//2,b-w//2,a+w//2,b+w//2),fill=c)
    d.ellipse((x-28,y-3,x+28,y+4),'#090e13')
    base=np.diag([1,-1,-1])
    for side,s,c in [('L',-1,'#7992a5'),('R',1,color)]:
        hip=root+[s*.125,0,0]
        leg=base@m['Thigh_'+side]
        knee=hip+leg@[0,.375,0]
        limb([hip,knee,knee+leg@m['Leg_'+side]@[0,.375,0]],c,6)
        arm=chest@base@m['Arm_'+side]
        shoulder=neck+chest@[s*.375,-.12,0]
        elbow=shoulder+arm@[0,.30,0]
        wrist=elbow+arm@rotation({'rot':quat(-6)})@m['Hand_'+side]@[0,.273,0]
        limb([neck,shoulder,elbow,wrist],c,5)
        if side=='L':
            limb([root,neck],'#b4c5d2',13)
            a,b=pt(neck+chest@m['Head']@[0,.215,0])
            d.rounded_rectangle((a-8,b-8,a+8,b+8),2,fill='#edf5fc')
            d.rectangle((a+2,b-2,a+8,b+1),'#273442')


def build():
    font=ImageFont.truetype('msyh.ttc',16)
    small=ImageFont.truetype('msyh.ttc',13)
    lang=read_json(ASSETS/'lang/zh_cn.json')
    bg=Image.new('RGB',(984,852),'#0a0d10')
    d=ImageDraw.Draw(bg)
    cells=[]
    for row,(path,color) in enumerate(zip(STYLES,COLORS)):
        y=5+121*row
        d.text((36,y+56),lang['path.sincrown.'+path],color,font,anchor='mm')
        nodes=read_json(ASSETS.parents[1]/'data/sincrown/skill_trees'/f'{path}.json')['nodes']
        for n in nodes:
            if not n.get('slot'): continue
            x=68+228*(n['slot']-1)
            key=n['action']
            tr=read_json(ASSETS/'animmodels/animations/skills'/f'{key}.json')['animation']
            duration=tr[0]['time'][-1]
            d.rounded_rectangle((x,y,x+222,y+114),7,fill='#18222b')
            d.text((x+110,y+32),lang['skill.sincrown.'+key],'#edf5fc',font)
            d.text((x+110,y+58),f'{duration:.2f} s',color,small)
            d.line((x+110,y+86,x+202,y+86),'#354653',2)
            cells.append((tr,x,y,color,duration))
    frames=[]
    for i in range(56):
        im=bg.copy()
        d=ImageDraw.Draw(im)
        for tr,x,y,color,duration in cells:
            t=i*.025
            pose(d,tr,t,x+54,y+100,color)
            d.line((x+110,y+86,x+110+round(92*min(t/duration,1,(1.4-t)/.2)),y+86),color,2)
        frames.append(im)
    frames[16].save(PREVIEWS/'skill_reel.png')
    frames[0].save(PREVIEWS/'skill_reel.gif',save_all=True,append_images=frames[1:],duration=50,loop=0)


if __name__=='__main__':
    build()
