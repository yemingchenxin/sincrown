"""Build local v9.3 test packs from the v9.2 release and Gradle testRelease."""
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
import json, hashlib, re

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT.parent / 'sincrown-modpack/dist'
VERSION = 'v9.3.4'
OUT = ROOT / 'out' / (VERSION+'-full')
REMOVED = ('mods/bettercombat-', 'mods/ysm-', 'mods/epicysm-')
OLD_KEYS = ('keybinds.bettercombat.', 'key.yes_steve_model.', 'key.epicysm.')
GREED = 'config/paxi/datapacks/sincrown_eclipse_pack/data/sincrown/tags/item/greed/'
# SinCrown's partial armor penetration and protection budgets use vanilla mitigation.
MITIGATION = b'''combat_rules {
    S:"Protection Formula"=1 - min(0.04 * protPoints, 0.8)
    S:"Armor Formula"=1 - min(max(armor - damage / (2 + toughness / 4), armor / 5), 20) / 25
}
'''
OUT.mkdir(exist_ok=True, parents=True)
NAME = 'SinCrown-Eclipse-Pack-'
KEYS = {'key.sincrown.slot_1':'c', 'key.sincrown.tree':'j', 'key.curios.open.desc':'page.down',
        'key.irons_spellbooks.spellbook_cast':'x','key.irons_spellbooks.spell_wheel':'grave.accent',
        'key.jade.show_details':'right.control','key.epicfight.dodge':'left.alt',
        'key.epicfight.emote':'unknown','key.epicfight.weapon_innate_skill':'key.mouse.4',
        'key.jei.showRecipe2':'unknown',
        'key.epicfight.switch_mode':'r','key.epicfight.lock_on':'g','key.epicfight.skill_gui':'k'}
KEYS = {k: v if v.startswith('key.') else 'key.keyboard.'+v for k,v in KEYS.items()}


def encode(obj):
    return (json.dumps(obj, ensure_ascii=False, indent=2)+'\n').encode()


def patch(name, data):
    if name == 'options.txt':
        lines = [s for s in data.decode().splitlines() if not s.startswith('key_')
                 or (s[4:].split(':')[0] not in KEYS and not s[4:].startswith(OLD_KEYS))]
        return ('\n'.join(lines + ['key_'+k+':'+v for k,v in KEYS.items()])+'\n').encode()
    if name == 'kubejs/config/sincrown_keys.json':
        keys = json.loads(data)
        keys = {k:v for k,v in keys.items() if not k.startswith(OLD_KEYS)}
        keys.update(KEYS)
        return encode(keys)
    if name.endswith(('zh_cn.snbt','sincrown_starter_kit.js')):
        text = data.decode().replace('K 技能','J 技能').replace('按 G ','按 PageDown ')
        text = re.sub(r'\bK\b','J',text)
        return re.sub(r'\bR(?=\s*[/、]\s*V)', 'C',text).encode()
    if name.endswith('pack_guide.js'):
        guide = data.decode().replace("['佯攻','keybinds.bettercombat.feint'], ", '')
        return guide.replace('  const groups = [', """  const groups = [
    ['罪冕 · 技能', '怠惰技能可按住蓄力。',
      ['技能一','key.sincrown.slot_1'], ['技能二','key.sincrown.slot_2'],
      ['技能三','key.sincrown.slot_3'], ['技能四','key.sincrown.slot_4'],
      ['技能树','key.sincrown.tree'], ['贪婪宝库','key.sincrown.greed_vault']],
    ['史诗战斗', '切换战斗模式后使用。',
      ['战斗模式','key.epicfight.switch_mode'], ['锁定','key.epicfight.lock_on'],
      ['闪避','key.epicfight.dodge'], ['武器技','key.epicfight.weapon_innate_skill'],
      ['战斗技能','key.epicfight.skill_gui']],""").encode()
    return data


with ZipFile(ROOT/'build/distributions/sincrown-0.9.0-test.zip') as release:
    jars = {n:release.read(n) for n in release.namelist() if n.endswith('.jar')}
    credits = release.read('README.txt').split(b'SinCrown: Eclipse 0.9.0 ' )[-1]
assert len(jars)==7 and jars['mods/sincrown-0.9.0.jar']==(ROOT/'build/libs/sincrown-0.9.0.jar').read_bytes()

def pack(server=False, lite=False):
    suffix = '-server.zip' if server else '.mrpack'
    version = VERSION + ('-lite' if lite else '-full')
    dest = OUT/(NAME+version+suffix)
    prefix = '' if server else 'overrides/'
    with ZipFile(BASE/(NAME+'v9.2'+suffix)) as base, ZipFile(dest,'w',ZIP_DEFLATED,compresslevel=1) as out:
        if not server:
            idx = json.loads(base.read('modrinth.index.json'))
            idx['versionId'] = version
            if lite: idx['name'] += ' Lite'
            idx['files'] = [] if lite else [f for f in idx['files'] if not f['path'].startswith(REMOVED) and f['path'] not in jars]
            for f in idx['files']:
                data = (BASE.parent/'overrides'/f['path']).read_bytes()
                assert len(data)==f['fileSize'] and all(hashlib.new(k,data).hexdigest()==v for k,v in f['hashes'].items()), f['path']
                out.writestr(prefix+f['path'],data)
            idx['files'] = []
            out.writestr('modrinth.index.json',encode(idx))
        if not lite:
            if server:
                out.writestr('config/sincrown-safe-epic-bindings.flag',
                             'Skip EpicFightCapabilities, PlayerPatch and ServerPlayerPatch globals on dedicated servers.\n')
            out.writestr(prefix+'config/apotheosis/apothic_attributes.cfg',MITIGATION)
            # A transfer or reflection has already been scaled by the incoming hit.
            out.writestr(prefix+'config/paxi/datapacks/sincrown_eclipse_pack/data/apothic_attributes/tags/damage_type/cannot_critically_strike.json',
                         encode(dict(replace=False,values=['sincrown:lust_transfer','sincrown:reflection'])))
            for path in base.namelist():
                n = path.removeprefix(prefix)
                if n in jars or n.startswith(REMOVED + ('mods/sincrown-',)) or path=='modrinth.index.json': continue
                if n == GREED+'blacklist.json':
                    blacklist = json.loads(base.read(path))
                    gold = [v for v in blacklist['values'] if v['id'] in ('minecraft:gold_nugget','#c:nuggets/gold')]
                    assert len(gold)==2
                    blacklist['values'] = [v for v in blacklist['values'] if v not in gold]
                    out.writestr(path,encode(blacklist))
                    out.writestr(prefix+GREED+'loot_only.json',encode(dict(replace=False,values=gold)))
                    continue
                out.writestr(path,patch(n,base.read(path)))
        else:
            out.writestr(prefix+'options.txt','version:3955\nlang:zh_cn\nkey_key.curios.open.desc:key.keyboard.page.down\n')
        for n,b in jars.items():
            if server and n.startswith(('mods/photon-', 'mods/ldlib2-')): continue
            out.writestr(prefix+n,b)
        out.writestr(prefix+'SinCrown-credits.txt',credits)
    with ZipFile(dest) as a:
        assert a.testzip() is None and len(set(a.namelist()))==len(a.namelist())
        paths=[n.removeprefix(prefix) for n in a.namelist() if n.endswith('.jar')]
        if not server:
            assert json.loads(a.read('modrinth.index.json'))['files']==[]
            if not lite:
                options=a.read('overrides/options.txt').decode().splitlines()
                keys=json.loads(a.read('overrides/kubejs/config/sincrown_keys.json'))
                for k,v in KEYS.items():
                    assert keys[k]==v and 'key_'+k+':'+keys[k] in options
                    if v == 'key.keyboard.unknown': continue
                    assert sum(line.endswith(':'+keys[k]) for line in options)==1,k
                assert not any(k.startswith(OLD_KEYS) for k in keys)
                assert not any(line[4:].startswith(OLD_KEYS) for line in options)
        assert not any(n.lower().startswith(REMOVED) for n in paths)
        assert len(paths)==len(set(paths))==(7 if lite else 48 if server else 60)
        print(dest.name,len(paths),'mods',dest.stat().st_size//1048576,'MiB',flush=True)
    return dest


files=[pack(),pack(server=True)]
(OUT/'SHA256SUMS.txt').write_text(''.join(hashlib.sha256(p.read_bytes()).hexdigest()+'  '+p.name+'\n' for p in files))
