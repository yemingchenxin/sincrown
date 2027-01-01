"""Wearable 64x64 humanoid UV atlases, relief geometry, inventory art and recipes."""
from PIL import Image, ImageDraw, ImageColor
from .common import ASSETS, PREVIEWS, ROOT, save_png, read_json, write_json

DATA = ROOT/'src/main/resources/data'
SLOTS = ['helmet','chestplate','leggings','boots']
SETS = {
    'envy': ('裂镜','Riftglass','mirror_plate','0a0d10 1a2228 44525b 839b9f 0f5c42 2ad69f b8fff0',
             '连续命中同一敌人时描边 1 秒。','Repeat hits trace the foe for 1s.',
             '窃盾或取得精粹后 4 秒，对该目标追伤 8%，每秒至多 7 点。','After theft: +8% vs that foe for 4s (7/s max).'),
    'wrath': ('烬角','Cinderhorn','ashen_ingot','160f19 32212a 573439 996052 9c2214 ff5020 ffc15a',
              '受击后 3 秒击退抗性 +15%，冷却 8 秒。','Hit: +15% knockback resist for 3s (8s CD).',
              '燃血或震出余烬后 4 秒追伤 4%，每秒至多 4 点。','Burn blood or shed an ember: +4% for 4s (4/s max).'),
    'greed': ('金库','Vaultkeeper','warden_ingot','101820 123734 28625a 68a398 955024 f6b63c fff6a0',
              '吸引 5 格内可拾取的掉落物。','Attract available drops within 5 blocks.',
              '满蓄普攻弹射至多 3 个次目标，各 25% 实伤，上限 6，冷却 3 秒。','Charged melee ricochets to 3 foes for 25% (6 max, 3s CD).'),
    'lust': ('棘吻','Thornkiss','porcelain_silk','1b101f 441629 80273e bd6464 b61d46 ff7492 fff0dd',
             '连续满蓄命中同一敌人，移速 +10%，持续 2 秒，冷却 8 秒。','Repeat charged melee: +10% speed for 2s (8s CD).',
             '对标记者追伤 6%（每秒至多 6 点），引爆痴痛为队友补 2 点盾。','Marked: +6% (6/s max). Bursting pain grants an ally 2 shield.'),
    'sloth': ('停摆','Stillhour','slumber_crystal','0b1025 192546 334d78 789dcf 946438 e7b465 b0efff',
              '拉弓或进入蓄力架势时移速 +8%。','+8% movement while drawing or in stance.',
              '蓄力受击抵消 2 点，随后 1 秒步行如静立积怠势，冷却 12 秒。','Charging: block 2 damage and build inertia walking for 1s (12s CD).'),
    'gluttony': ('腐蜜','Rotcomb','honey_chitin','191318 43301b 776328 ab914a c76913 ffa813 fff0bc',
                 '半血以下受击获得 2 点盾，持续 4 秒，冷却 18 秒。','Hit at half health or less: 2 shield for 4s (18s CD).',
                 '猛噬命中回复 2 点生命，溢出转为暴食盾，冷却 6 秒。','Devour Bite heals 2; excess becomes Maw shield (6s CD).'),
    'pride': ('天冕','Empyrean','marble_shard','1a1227 422368 8961b6 f0e7ed b16d32 f2bd52 fff9cd',
              '满蓄普攻获得 10% 击退抗性，持续 3 秒。','Charged melee: +10% knockback resist for 3s.',
              '满蓄普攻向 3 个次目标发射王印，各 30% 实伤，上限随通关 5～8，冷却 2 秒。','Charged melee hits 3 more foes for 30% (5–8 max, 2s CD).')}

# The same pixel relief drives the inventory silhouettes and the client model.
HEAD = {
'envy':['22233222','23322221','32111116','21000651','10666501','11000011','12100121','01222210'],
'wrath':['12244221','23455432','21244212','10044001','16500561','21011012','12100121','01100110'],
'greed':['56622665','45533554','55422455','10055001','16055061','15055051','15044051','04555540'],
'lust':['36611663','66633666','64666646','60066006','66066066','16666661','16600661','01666610'],
'sloth':['12233221','23322222','32111122','21000012','10600601','21000012','32100122','12322221'],
'gluttony':['23455432','33566532','42155124','16000061','04600640','10000001','21600612','12355321'],
'pride':['45566554','56622665','34555543','35000053','35000053','15000051','15000051','04555540']}
CREST = {
'envy':['21000012','12500521','01266210','00155100','00041000'],
'wrath':['51000015','45100154','14655641','01566510','41055014'],
'greed':['00455400','04566540','05600550','05500550','04500540','00455400'],
'lust':['00300300','03455430','34566543','03455430','00344300','00033000'],
'sloth':['00555500','05165150','05155550','05111150','00555500','00041000','00055000'],
'gluttony':['34555543','16066061','10000001','10044001','16066061','34555543'],
'pride':['50066005','55455455','05522550','00533500','00055000']}


def stamp(im, x, y, lines, colors):
    for j,row in enumerate(lines):
        for i,n in enumerate(row):
            if n != '.': im.putpixel((x+i,y+j),colors[int(n)] if n!=' ' else (0,0,0,0))


def base(im, x,y,w,h,d,colors,kind,gold):
    # Unwrap the six faces with a left key light and dark bevels on the bottom.
    for u,v,a,b,front in [(x,y+d,d,h,False),(x+d,y+d,w,h,True),(x+d+w,y+d,d,h,False),
                           (x+2*d+w,y+d,w,h,False),(x+d,y,w,d,False),(x+d+w,y,w,d,False)]:
        for j in range(b):
            for i in range(a):
                k = 1 + int((i+j//3)%a < a//2) + int(j==0 or i==0)
                if i==a-1 or j==b-1: k=0
                if j in (1,b-3) and kind!='head': k=5 if gold else 3
                if kind=='boot' and j<6 and v==y+d: continue
                if kind=='boot' and v==y and u==x+d: continue
                if kind=='pants' and j>7 and v==y+d: continue
                if kind=='belt' and (j<9 or v==y) or kind=='pants' and v==y and u>x+d: continue
                im.putpixel((u+i,v+j),colors[k])


def atlas(name,c):
    a,b=[Image.new('RGBA',(64,64)) for _ in range(2)]
    gold=name in ('pride','greed','gluttony')
    for tex,x,y,w,h,d,kind in [(a,0,0,8,8,8,'head'),(a,16,16,8,12,4,'body'),(a,40,16,4,12,4,'arm'),
                                 (a,0,16,4,12,4,'boot'),(b,0,16,4,12,4,'pants'),(b,16,16,8,12,4,'belt')]:
        base(tex,x,y,w,h,d,c,kind,gold)
    stamp(a,8,8,HEAD[name],c)
    stamp(a,20,20,['32000023','23211232','12233221','01222210','12111121','21222212','12211221','01122110','21011012','43255234','55466455','01144110'],c)
    stamp(a,20,22,CREST[name],c)
    stamp(a,44,20,['3322','6554','5224','1441','0110','3221','2110','3442','2564','1451','2210','1000'],c)
    stamp(b,4,20,['3221','4221','5211','4210','3221','1632','2541','0110'],c)
    stamp(a,4,26,['3552','2411','1210','2321','3211','1000'],c)
    stamp(a,32,20,['33222233','12511521','01255210','10155101','21066012','12155121','01244210','10122101','21011012','43255234','55466455','01144110'],c)
    # UV swatches for raised details, shaded top / side / lower edges.
    for i in range(7):
        for y in range(8):
            for x in range(16):
                k=i
                if i and (x==0 or y==0): k=min(i+1,3 if i<4 else 6)
                if i and y>=5: k=max(i-1,0)
                if i==3 and name=="pride": k=3
                a.putpixel((i%4*16+x,32+8*(i//4)+y),c[k])
    return a,b


def ornaments(name):
    boxes=[]
    def add(bone,shade,x,y,z,w,h,d):
        assert 2*(w+d)<=16 and h+d<=8
        boxes.append((bone,shade,x,y,z,w,h,d))
    for s in (-1,1):
        arm='right_arm' if s<0 else 'left_arm'
        def horn(i,x,y,w,h,z=-2,d=3): add('head',i,s*x-(w if s<0 else 0),y,z,w,h,d)
        def pad(i,x,y,w,h,z=-2,d=4): add(arm,i,s*x-(w if s<0 else 0),y,z,w,h,d)
        pad(5 if name in ('greed','pride','gluttony') else 2,1,-3.55,3,2,-3.1,5)
        if name=='wrath':
            horn(2,4,-7,3,3); horn(4,6,-9,2,3); horn(5,6,-11,1,2); pad(4,3,-5,1,2,-3.2)
        elif name=='pride':
            for i in range(3):
                pad(3,3+i,-4-i,1,4,-2.65+.15*i,4)
                pad(5,3+i,-5-i,1,1,-2.65+.15*i,4)
            horn(5,3,-12,1,3,-5.1,2); horn(5,0,-10,4,2,-5.2,1)
            horn(5,3,-11,1,3,3.1,1); horn(5,0,-10,4,2,3.5,1)
        elif name=='gluttony':
            horn(3,2,-10,1,2); horn(5,3,-11,2,1); pad(4,3,-2,2,3,-3.2)
            add('body',6,2*s-.5,2,-3.7,1,2,1); add('body',6,2*s-.5,7,-3.7,1,1,1)
        elif name=='greed':
            horn(5,3,-10,2,2); pad(4,2,-2,3,2,-3.18,5); pad(5,3,0,2,1,-3.22,5)
        elif name=='lust':
            pad(4,3,-5,1,3,-3.15); pad(5,2,-4,1,2,-3.2)
        elif name=='sloth':
            horn(2,4,-8,1.5,5,-4,3); pad(3,3,-2,2,2,-3.2)
        elif s<0:
            for j in range(3): pad(5,2+j,-6+j,1,5,-3.25+j*.05,2); pad(6,2+j,-7+j,1,1,-3.25+j*.05,2)
    if name=='lust':
        add('head',4,2,-9,-5.3,4,4,2);add('head',5,3,-8,-5.7,2,2,1);add('head',4,4,-7,-6,1,1,1)
    if name=='pride': add('head',5,-.5,-13,-5.3,1,4,1);add('head',2,-.5,-10,-5.4,1,1,1)
    if name=='sloth': add('body',5,-.5,7,-3.4,1,3,1);add('body',6,-1,9,-3.6,2,2,1)
    if name=='greed': add('body',5,-1.5,4,-3.4,3,3,1);add('body',0,-.5,5,-3.6,1,2,1)
    return boxes


def front(a,b,boxes,c,part=None):
    man=Image.new('RGBA',(32,40))
    def paste(tex,x,y,w,h,u,v,flip=False):
        region=tex.crop((x,y,x+w,y+h))
        if flip: region=region.transpose(Image.Transpose.FLIP_LEFT_RIGHT)
        man.alpha_composite(region,(u,v))
    if part != 1: paste(a,8,8,8,8,12,6)
    if part != 0: paste(a,20,20,8,12,12,14)
    for side in (0,1):
        if part != 0: paste(a,44,20,4,12,8+12*side,14,side)
        paste(b,4,20,4,8,12+4*side,26,side)
        paste(a,4,26,4,6,12+4*side,32,side)
    draw=ImageDraw.Draw(man)
    for bone,k,x,y,z,w,h,d in boxes:
        if z>0 or part==0 and bone!="head" or part==1 and bone=="head": continue
        u,v={'head':(16,14),'body':(16,14),'right_arm':(10,16),'left_arm':(22,16)}[bone]
        x,y=int(u+x+.5),int(v+y+.5)
        draw.rectangle((x,y,x+w-1,y+h-1),fill=c[k])
    return man


def icons(a,b,boxes,c):
    for part,box in enumerate([(6,0,26,14),(3,8,29,26),(12,26,20,34),(12,32,20,38)]):
        man=front(a,b,boxes,c,part)
        crop=man.crop(box)
        crop=crop.crop(crop.getbbox())
        if box[1]>=26:
            split=Image.new('RGBA',(10,crop.height)); split.paste(crop.crop((0,0,4,crop.height)));split.paste(crop.crop((4,0,8,crop.height)),(6,0))
            if box[1]==26: ImageDraw.Draw(split).rectangle((3,0,6,1),fill=c[3])
            crop=split
        scale=14/max(crop.size); crop=crop.resize(tuple(round(n*scale) for n in crop.size),Image.Resampling.NEAREST)
        im=Image.new('RGBA',(16,16)); x,y=(16-crop.width)//2,(16-crop.height)//2
        for i,j in [(1,0),(-1,0),(0,1),(0,-1)]: im.paste(c[0],(x+i,y+j,x+i+crop.width,y+j+crop.height),crop)
        im.alpha_composite(crop,(x,y)); yield im


def build():
    sheet=Image.new('RGBA',(32*7,80),'#252637')
    geometry=['// Generated by tools/art_pipeline/path_armor.py.','package com.sincrown.client;','','import com.sincrown.sin.SinType;','import net.minecraft.client.model.geom.PartPose;','import net.minecraft.client.model.geom.builders.*;','','final class ArmorRelief {','    static void apply(SinType path, PartDefinition root) {','        switch (path) {']
    lang={locale:read_json(ASSETS/f'lang/{locale}.json') for locale in ['zh_cn','en_us']}
    for index,(name,(cn,en,material,palette,*tips)) in enumerate(SETS.items()):
        colors=[ImageColor.getcolor('#'+v,'RGBA') for v in palette.split()]
        a,b=atlas(name,colors); boxes=ornaments(name)
        for layer,img in enumerate([a,b],1): save_png(img,ASSETS/f'textures/models/armor/{name}_layer_{layer}.png')
        geometry.append(f'            case {name.upper()} -> {{')
        for n,(bone,k,*coords) in enumerate(boxes):
            args=', '.join(f'{v}f' for v in coords)
            geometry.append(f'                root.getChild("{bone}").addOrReplaceChild("detail{n}", CubeListBuilder.create().texOffs({k%4*16}, {32+k//4*8}).addBox({args}), PartPose.ZERO);')
        geometry.append('            }')
        man=front(a,b,boxes,colors); sheet.alpha_composite(man,(index*32,0))
        for i,(slot,icon) in enumerate(zip(SLOTS,icons(a,b,boxes,colors))):
            item=name+'_'+slot
            sheet.alpha_composite(icon,(index*32+i%2*16,44+i//2*18))
            save_png(icon,ASSETS/f'textures/item/{item}.png')
            write_json(ASSETS/f'models/item/{item}.json',{'parent':'minecraft:item/generated','textures':{'layer0':'sincrown:item/'+item}})
            pattern=[['###','# #'],['# #','###','###'],['###','# #','# #'],['# #','# #']][i]
            write_json(DATA/f'sincrown/recipe/{item}.json',{'type':'minecraft:crafting_shaped','category':'equipment','pattern':pattern,'key':{'#':{'item':'sincrown:'+material}},'result':{'id':'sincrown:'+item}})
            lang['zh_cn']['item.sincrown.'+item]=cn+['头盔','胸甲','护腿','战靴'][i]
            lang['en_us']['item.sincrown.'+item]=en+' '+slot.title()
        key='armor.sincrown.'+name
        lang['zh_cn'][key+'.pair']='2 件 · '+tips[0]
        lang['zh_cn'][key+'.full']='4 件（主修'+['嫉妒','暴怒','贪婪','色欲','懒惰','暴食','傲慢'][index]+'）· '+tips[2]
        lang['en_us'][key+'.pair']='2 pcs · '+tips[1]
        lang['en_us'][key+'.full']='4 pcs ('+name.title()+') · '+tips[3]
    for slot,tag in zip(SLOTS,['head','chest','leg','foot']):
        write_json(DATA/f'minecraft/tags/item/{tag}_armor.json',{'replace':False,'values':['sincrown:'+name+'_'+slot for name in SETS]})
    for locale,lines in lang.items():
        write_json(ASSETS/f'lang/{locale}.json',lines)
        zh=locale=='zh_cn'
        pages=[{'type':'patchouli:text','text':(
            '每套用 24 件同种罪域材料锻造，铁砧修理也用同种材料。$(br2)两件效果可混搭，四件效果还需主修对应途径。更换装备不会重置冷却。'
            if zh else 'Craft a suit with 24 matching realm materials. Use the same material for anvil repairs.$(br2)Mix two pairs freely. Four pieces require a matching main path. Swapping gear never resets cooldowns.')}]
        for name,record in SETS.items():
            pages.append({'type':'patchouli:spotlight','item':f'sincrown:{name}_chestplate',
                          'text':'$(br2)'.join(lines[f'armor.sincrown.{name}.{k}'] for k in ['pair','full'])})
            for i in (0,2):
                pages.append({'type':'patchouli:crafting','recipe':f'sincrown:{name}_{SLOTS[i]}','recipe2':f'sincrown:{name}_{SLOTS[i+1]}'})
        write_json(ASSETS/f'patchouli_books/apocalypse_book/{locale}/entries/path_armor.json',
                   {'name':'七途径盔甲' if zh else 'Armor of the Seven Paths','category':'sincrown:origin',
                    'icon':'sincrown:envy_chestplate','pages':pages})
    geometry.extend(['        }','    }','}'])
    (ROOT/'src/main/java/com/sincrown/client/ArmorRelief.java').write_text('\n'.join(geometry)+'\n',encoding='utf8')
    save_png(sheet.resize((1344,480),Image.Resampling.NEAREST),PREVIEWS/'path_armor.png')


if __name__=='__main__': build()
