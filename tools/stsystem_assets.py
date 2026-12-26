"""Regenerate the original STSystem pixel sprites and Minecraft resource definitions. Requires Pillow."""
from pathlib import Path
from PIL import Image, ImageDraw
import json

root=Path(__file__).resolve().parents[1]/'src/main/resources'
a=root/'assets/shortcutterminal'
d=root/'data/shortcutterminal'
ns='shortcutterminal:'

def dump(p,obj):
    p.parent.mkdir(parents=True,exist_ok=True)
    p.write_text(json.dumps(obj,ensure_ascii=False,indent=2)+'\n')

def canvas(n):
    global im,draw
    im=Image.new('RGBA',(n,n));draw=ImageDraw.Draw(im)

def box(x,y,r,b,c):draw.rectangle((x,y,r,b),'#'+c)
def dot(x,y,c):box(x,y,x,y,c)
def save(name,block=False):
    im.save(a/'textures'/('block' if block else 'item')/(name+'.png'))
    if not block:dump(a/f'models/item/{name}.json',{'parent':'minecraft:item/generated','textures':{'layer0':ns+'item/'+name}})

ink='0c1426';shade='23374c';steel='52677c';light='a0bed1';ice='e1f7ff';gold='f6b655'
colors=['4eeada','76bcff','c6a1ff','fd9bac','ffc464','afed81']
nums=['111101101101111','010110010010111','111001111100111','111001111001111','101101111001001','111100111001111','111100111101111','111001010010010','111101111101111','111101111001111']
parts=[f'os_code_{n:02}' for n in range(1,61)]
for i,name in enumerate(parts):
    canvas(16); c=colors[i//10]
    box(1,2,14,14,ink);box(2,1,11,1,ink);box(2,15,13,15,ink);box(2,2,11,2,light)
    box(2,3,13,13,steel);box(2,3,2,12,light);box(3,3,12,11,shade);box(4,4,11,10,ink)
    box(4,2,9,2,c);box(12,3,13,4,c);dot(13,3,ice)
    for k,digit in enumerate(name[-2:]):
        for j,val in enumerate(nums[int(digit)]):
            if val=='1':dot(4+4*k+j%3,5+j//3,ice if k else c)
    for x in range(4,13,2):box(x,12,x,14,gold);dot(x,12,'fff2b9')
    save(name)
canvas(16)
box(1,3,14,13,ink);box(2,2,13,14,ink);box(2,3,13,12,'523887');box(3,2,12,2,'dab6ff');box(3,4,12,11,'121b3e')
for y in [5,7,9]:
    box(5,y,10,y,'6dfadf');box(6,y+1,9,y+1,'3688c6');dot(5,y,ice)
box(2,5,2,10,'ad8af5');box(13,5,13,10,'ad8af5');box(5,13,10,13,'9b73e1')
for x in [4,6,8,10,12]:dot(x,12,gold)
save('system_data_package')
canvas(32)
box(1,6,4,26,ink);box(0,5,4,7,ink);box(1,6,3,6,ice);box(2,7,3,25,light);box(4,7,29,24,ink);box(5,8,28,23,'10605c')
box(6,24,15,26,ink);box(17,24,25,26,ink)
for x in [*range(7,15),*range(18,25)]:box(x,24,x,25,gold if x%2 else 'ca7738')
box(4,9,30,21,ink);box(5,10,29,20,steel);box(5,10,27,10,light);box(12,8,23,8,'73f0c0');box(21,21,29,21,'5bede9')
for cx in [11,23]:
    draw.ellipse((cx-5,10,cx+5,20),'#0c1728');draw.ellipse((cx-4,11,cx+4,19),'#253750')
    for u,v in [(0,-4),(1,-4),(2,-3),(1,-2),(0,-1),(-1,-2)]:
        for _ in range(4):dot(cx+u,15+v,'86b6c9' if abs(u)+abs(v)>3 else '466d89');u,v=-v,u
    box(cx-1,14,cx+1,16,'0e1a28');dot(cx,15,'87ffe3')
for y in [11,16]: box(1,y,3,y+2,shade);box(1,y,2,y,ice)
save('gpu')
blocks=['system_compiler','data_flasher','server']
for k,name in enumerate(blocks):
    c=colors[[2,0,4][k]]
    for face in ['front','top','side']:
        canvas(32);box(0,0,31,31,ink);box(1,1,30,30,steel);box(1,1,30,1,light);box(1,2,1,29,'7593aa');box(2,29,30,30,'24344a');box(3,3,28,28,shade)
        for x in [2,29]:
            for y in [2,29]:box(x-1,y-1,x,y,ink);dot(x-1,y-1,light)
        if face=='top':
            box(5,5,26,26,steel);box(6,6,25,25,ink)
            for j in range(8,25,3):box(8,j,23,j,'2f455c');box(8,j,8,j,c)
            for q in range(k+1):box(20+3*q,3,21+3*q,3,c)
        elif face=='side':
            for y in range(6,24,3):
                for x in (5,17):box(x,y,x+9,y+1,ink);box(x,y+1,x+9,y+1,'43596e')
            box(5,26,26,26,ink);box(6,26,13+4*k,26,c)
        elif k==2:
            for y in [4,10,16,22]:
                box(4,y,27,y+5,ink);box(5,y+1,26,y+4,'415267');box(6,y+1,25,y+1,'708595')
                for x in range(7,20,2):box(x,y+2,x,y+3,ink)
                box(22,y+2,23,y+3,c);dot(25,y+2,'6bffb5')
        elif k==0:
            box(4,4,27,20,ink);box(5,5,26,19,'253052');box(6,6,25,18,'131e35')
            for i in range(5):
                for x in [12-i,19+i]:box(x,8+i,x+1,8+i,c);box(x,16-i,x+1,16-i,c)
            for y in range(7,18):dot(17-(y-7)//3,y,ice)
            box(5,23,25,26,ink);box(6,24,20,24,c);dot(24,24,'7dffa3')
        else:
            for x in [5,18]:
                box(x,5,x+8,21,ink);box(x+1,6,x+7,20,'315369');box(x+2,8,x+6,18,ink);box(x+2,17,x+6,18,c)
                for y in range(9,16,2):dot(x+3,y,gold)
            box(14,13,17,13,ice);box(16,12,16,14,ice);box(6,24,25,26,ink);box(7,25,22,25,c)
        save(name+'_'+face,True)
    side=ns+'block/'+name+'_side'
    textures=dict.fromkeys(['particle','east','west','down'],side)
    textures.update(up=ns+'block/'+name+'_top',north=ns+'block/'+name+'_front',south=ns+'block/'+name+'_front')
    model=ns+'block/'+name
    dump(a/f'models/block/{name}.json',{'parent':'minecraft:block/cube','textures':textures})
    dump(a/f'models/item/{name}.json',{'parent':model})
    dump(a/f'blockstates/{name}.json',{'variants':{'':{'model':model}}})
    dump(d/f'loot_table/blocks/{name}.json',{'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':ns+name}],'conditions':[{'condition':'minecraft:survives_explosion'}]}]})

p=root/'data/minecraft/tags/block/mineable/pickaxe.json';tag=json.loads(p.read_text());tag['values']=list(dict.fromkeys(tag['values']+[ns+n for n in blocks]));dump(p,tag)
dump(root/'data/neoforge/loot_modifiers/global_loot_modifiers.json',{'replace':False,'entries':[ns+'os_fragments']})
dump(d/'loot_modifiers/os_fragments.json',{'type':ns+'os_fragments','conditions':[]})
keys={'C':'advanced_circuit','M':'machine_casing','B':'terminal_motherboard','D':'display_screen','R':'ram_4gb','S':'ssd_64gb','G':'gpu','W':'logic_wafer','H':'minecraft:heavy_weighted_pressure_plate','A':'minecraft:amethyst_shard','I':'minecraft:iron_ingot','F':'minecraft:blaze_rod'}
for name,pattern in zip([*blocks,'gpu'],[['CDC','RBR','MSM'],['CHC','ABA','MIM'],['GCG','RBR','MSM'],['IFI','CWC','IAI']]):
    recipe={k:{'item':keys[k] if ':' in keys[k] else ns+keys[k]} for k in sorted(set(''.join(pattern)))}
    dump(d/f'recipe/{name}.json',{'type':'minecraft:crafting_shaped','pattern':pattern,'key':recipe,'result':{'id':ns+name,'count':1}})
labels={'private':('仅服务器拥有者或管理员可操作','Owner or operator only'),'installed':('已刷入 STSystem · 图形桌面就绪','STSystem installed · Desktop ready'),'low':('已刷入 STSystem · 桌面需要 L2、4 GB RAM、64 GB SSD，已回退命令行','STSystem · Desktop needs L2 / 4 GB RAM / 64 GB SSD. Console mode.'),'min':('桌面要求：L2 / 4 GB RAM / 64 GB SSD','Desktop: L2 / 4 GB RAM / 64 GB SSD'),'script':('任务脚本','Program'),'pause':('暂停','Hold'),'go':('继续','Run'),'run':('部署','Deploy'),'reload':('重读','Reload'),'reset':('重启','Init'),'delete':('删除','Delete'),'import':('从终端路径载入','Import ST path'),'confirm':('再次点击删除以确认','Press Delete again to confirm'),'invalid':('脚本或路径无效，原任务未变更','Invalid source or path; job unchanged'),'ram':('内存条','RAM module'),'reuse':('系统数据包可永久复用','The system image is reusable'),'done':('已完成','Ready'),'files':('文件','Files'),'about':('系统','Info'),'home':('桌面','Home'),'terminal':('终端','Shell'),'filename':('名称','Name'),'new':('新文件','New file'),'mkdir':('新目录','Folder'),'save':('保存','Save'),'back':('放弃并返回','Discard'),'saved':('已保存到本地终端','Saved to local terminal'),'unsaved':('请先保存或放弃编辑','Save or discard edits first'),'full':('写入失败，请检查存储配额','Write failed. Check storage.'),'badname':('名称不可用','Name unavailable'),'welcome':('从下方任务栏打开应用','Open an app from the dock')}
for i,loc in enumerate(['zh_cn','en_us']):
    p=a/f'lang/{loc}.json';tr=json.loads(p.read_text())
    for j,n in enumerate(parts): tr['item.shortcutterminal.'+n]=('STSystem 系统代码包 ' if not i else 'STSystem OS Code Package ')+f'{j+1:02}'
    for name,cn,en in zip(blocks+['gpu','system_data_package'],['系统编译器','数据刷入台','服务器','图形处理器 GPU','STSystem 系统数据包'],['System Compiler','Data Flashing Station','Server','GPU','STSystem Data Package']):
        tr[('block.' if name in blocks else 'item.')+'shortcutterminal.'+name]=[cn,en][i]
    tr.update({'stsystem.'+k:v[i] for k,v in labels.items()});dump(p,tr)
print('62 item sprites + 9 block faces; bilingual labels, models, loot and recipes generated')
