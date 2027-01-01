"""Camera-centred masonry. Local -Z points at the existing celestial landmark."""
from math import atan2, cos, sin, hypot, tau, pi
from random import Random
from struct import pack

import numpy as np
from PIL import Image, ImageDraw
from .common import ASSETS, PREVIEWS, save_png

def faces(blocks, palette):
    rng = Random(37)
    # Rays from the origin only cross cells in increasing Manhattan distance.
    # Reverse order gives correct occlusion with Minecraft sky depth writes off.
    for p in sorted(blocks, key=lambda v: sum(map(abs,v)), reverse=True):
        x,y,z = p
        mat = blocks[p]
        value = rng.uniform(.85,1.08) * (1 if mat>=3 else .88+.14*(y-x)/100)
        for axis, coord in enumerate(p):
            if not coord: continue
            sign = 1 if coord>0 else -1
            other = list(p)
            other[axis] -= sign
            if tuple(other) in blocks: continue
            shade = (.54 if x<0 else 1.21, .48 if y>0 else 1.29, 1)[axis]
            color = tuple(min(255, round(c*shade*value)) for c in palette[mat])
            corners = []
            for i,j in [(-1,-1),(1,-1),(1,1),(-1,1)]:
                v = [2*x,2*y,2*z]
                v[axis] -= sign
                v[(axis+1)%3] += i
                v[(axis+2)%3] += j
                corners.append(tuple(v))
            yield corners, color


def preview(name, elevation, mesh, size=1440):
    env = ASSETS/'textures/environment'
    def texture(key): return Image.open(env/(key+'.png')).convert('RGBA')
    sky = texture(name+'_sky')
    f = size*.51
    y,x = np.mgrid[:size,:size]
    x,y = (x-size/2)/f, (size/2-y)/f
    e = elevation*pi/180
    lat = np.arctan2(sin(e)+y*cos(e), np.hypot(x,cos(e)-y*sin(e)))
    yaw = {'treasury':0, 'fissure':.75}.get(name,.5)
    u = (yaw+np.arctan2(x,cos(e)-y*sin(e))/tau)%1
    im = Image.fromarray(np.asarray(sky)[((.5-lat/pi)*sky.height).astype(int), (u*sky.width).astype(int)])
    def overlay(pic, half):
        width = 2*round(half*f)
        h = round(width*pic.height/pic.width)
        im.alpha_composite(pic.resize((width,h)), ((size-width)//2,(size-h)//2))
    if name=='fissure':
        overlay(texture('fissure_eclipse'),45/46)
    draw = ImageDraw.Draw(im)
    for corners, color in mesh:
        draw.polygon([(size/2+f*x/z,size/2-f*y/z) for x,y,z in corners],color)
    return im.convert('RGB')


def build():
    dest = ASSETS/'sky'
    dest.mkdir(exist_ok=True)
    from .monuments import build as build_monuments
    build_monuments()
    mesh = []
    palette = [bytes.fromhex(c) for c in '100c17 241923 433039 75504a b23717 ff6614 ffd065 fff4ac'.split()]
    for key,model in [('fissure', inferno), ('blade', blade)]:
        layer = list(faces(model(),palette))
        with (dest/(key+'_sky.mesh')).open('wb') as out:
            for corners,color in layer:
                out.write(pack('>12h3B',*(v for corner in corners for v in corner),*color))
        mesh.extend(layer)
    save_png(preview('fissure',90-.32*180/pi,mesh,800),PREVIEWS/'sky_masonry.png')


class Stone(dict):
    def box(self,x,y,z,w,h,d,mat):
        for a in range(x-w,x+w+1):
            for b in range(y-h,y+h+1):
                for c in range(z-d,z+d+1):
                    self[a,b,c] = mat

    def gem(self,x,y,z,width,height,fire):
        for a in range(-width,width+1):
            for b in range(-height,height+1):
                r = abs(a)/width + abs(b)/height
                if r>1: continue
                color = 1 if r>.88 else 5 if r>.71 else 2 if r>.55 else fire
                if a<=0 and b>=0 and r<.42: color = 6
                for k in range(int(5*(1-r))+2): self[x+a,y+b,z-k] = color


def inferno():
    m = Stone()
    # Fractured basalt battlements. Each sector sits at a different depth.
    for x in range(-89,90):
        for y in range(-89,90):
            r = hypot(x,y)
            a = atan2(x,y)*14/tau
            bay = round(a)
            u = a-bay
            z = 106+round(7*cos(bay*3))
            h = r-61-round(4*sin(bay*4)+u*7)
            if abs(u)<.43 and 0<h<12-abs(u)*10:
                m.box(x,y,z,0,0,6,4 if h<2 else 1 if h<7 else 0)
                if 3<h<4: m.box(x,y,z-7,0,0,1,3)
            if abs(u)*30<6-abs(h-6)*.27 and -9<h<26:
                m.box(x,y,z-5,0,0,10,2 if u>0 else 0)
                if abs(u)<.033 and h<13: m.box(x,y,z-16,0,0,1,5 if h<6 else 4)
            if abs(u)<.08 and 28<h<32: m.box(x,y,z-6,0,0,2,4)
    return m


def blade():
    m = Stone()
    # A tip-down greatsword with a split fuller and a pair of swept horns.
    for y in range(-79,24):
        w = min(10,(y+79)//3,7+(23-y)//9)
        for x in range(-w,w+1):
            edge = w-abs(x)
            mat = 5 if edge==0 else 4 if edge==1 else 2 if x<0 else 1
            if edge>1 and abs(x)>2:
                if abs(x)==w-2: mat = 3 if x<0 else 2
                elif (y-abs(x))%16==0: mat = 3
            if abs(x)<3: mat = 0
            if abs(x)<2 and y>-70: mat = 6 if y%17<4 else 5
            m.box(x,y,98,0,0,2+min(4,edge),mat)
    for y in range(22,81):
        w = 3 if y<66 else max(0,7-abs(y-70)//2)
        m.box(0,y,99,w,0,w,3 if y%5==0 else 1)
        m.box(0,y,98-w,0,0,1,4)
    for s in (-1,1):
        for t in range(65):
            x = round(49*sin(t*pi/132))
            y = round(21-14*sin(t*pi/66)+38*(t/64)**3)
            z = 95-t//5
            w = max(0,9-t//7)
            m.box(s*x,y,z,w,w,w,1)
            m.box(s*x,y+w,z,1,1,w,3 if t<48 else 5)
            m.box(s*x,y-w,z,1,1,w,4)
            if t in (18,30,41):
                for k in range(14): m.box(s*(x+k//3),y-w-k,z,max(0,3-k//4),0,2,2 if k<10 else 4)
        for t in range(65):
            x = round(49*sin(t*pi/132))
            y = round(21-14*sin(t*pi/66)+38*(t/64)**3)
            z = 95-t//5-max(0,9-t//7)
            m.box(s*x,y,z-2,1,1,2,5 if t<34 else 4)
            if t in (21,38,49): m.gem(s*x,y,z-4,3,5,5)
    for y in (-12,-29,-46): m.gem(0,y,90,4,7,5)
    m.gem(0,19,83,15,20,5)
    m.gem(0,69,90,5,9,5)
    return m


if __name__ == '__main__':
    build()
