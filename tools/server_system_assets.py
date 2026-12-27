"""Regenerate Server OS packages; requires Pillow."""
import json
from pathlib import Path
from PIL import Image, ImageDraw

assets = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/shortcutterminal'
digits = ['111101101101111','010110010010111','111001111100111','111001111001111','101101111001001','111100111001111','111100111101111','111001010010010','111101111101111','111101111001111']
colors = ['#46e0ab','#64c5ff','#a999ff','#ee9cd6','#fbc464','#f99974']

def write(path, value):
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2) + chr(10), encoding='utf-8')

def sprite(name, index):
    image = Image.new('RGBA', (16, 16))
    draw = ImageDraw.Draw(image)
    c = colors[(index - 1) // 50] if index else '#ffe08f'
    draw.rounded_rectangle((1, 1, 14, 14), 2, fill='#14202e', outline='#416679')
    draw.rectangle((3, 3, 12, 5), fill='#315366')
    draw.line((4, 3, 11, 3), fill=c)
    for x in (3, 5, 10, 12):
        draw.point((x, 13), fill=c)
        draw.point((x, 15), fill='#7396a8')
    if index:
        for col, digit in enumerate(f'{index:03d}'):
            for n, bit in enumerate(digits[int(digit)]):
                if bit == '1':
                    draw.point((2+col*4+n%3, 7+n//3), fill=c)
    else:
        draw.rectangle((4, 6, 11, 11), fill='#b67324', outline=c)
        draw.rectangle((6, 8, 9, 10), fill='#f9c44e')
        draw.point((10, 7), fill='#fff5c9')
    image.save(assets / 'textures/item' / f'{name}.png')
    write(assets / 'models/item' / f'{name}.json', {'parent':'minecraft:item/generated','textures':{'layer0':'shortcutterminal:item/'+name}})

names = [f'server_os_code_{i:03d}' for i in range(1,301)]
for i, name in enumerate(names, 1):
    sprite(name, i)
sprite('server_system_data_package', 0)
for locale in ('en_us','zh_cn'):
    p = assets / 'lang' / f'{locale}.json'
    lang = json.loads(p.read_text(encoding='utf-8'))
    lang.update({'item.shortcutterminal.' + name: 'SSCP' for name in names})
    lang['item.shortcutterminal.server_system_data_package'] = 'SSDP'
    for key, en, cn in [
        ('sscp_full','Server System OS Code Package','Server System OS Code Package（服务器系统代码包）'),
        ('ssdp_full','Server System Data Package','Server System Data Package（服务器系统数据包）'),
        ('package_number','Package #%s','代码包 #%s'),
        ('start','Start','开始'),
        ('server_build','Server OS Build','编译服务器系统'),
        ('server_convert','Convert STSystem Image','转编译终端系统包'),
        ('server_os_required','Install Server OS with an SSDP first.','请先使用 SSDP 刷入服务器系统。')]:
        lang['stsystem.' + key] = en if locale == 'en_us' else cn
    write(p, lang)
print('Generated 300 numbered SSCP sprites and one SSDP sprite.')
