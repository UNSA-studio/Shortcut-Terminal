"""Check that every exposed ST option has a real consumer and both translations."""
import json
from pathlib import Path
p = Path(__file__).resolve().parent.parent
j = p / 'src/main/java/unsa/st/com'
config = (j / 'config/STConfig.java').read_text()
consumers = chr(10).join(f.read_text() for f in j.rglob('*.java')
                          if f.name != 'STConfig.java' and 'testing' not in f.parts)
langs = [json.loads((p / ('src/main/resources/assets/shortcutterminal/lang/' + code + '.json')).read_text())
         for code in ['zh_cn', 'en_us']]
fields = []
for line in config.splitlines():
    if 'public static final ModConfigSpec.' not in line or '_SPEC =' in line:
        continue
    name = line.split(' = ')[0].split()[-1]
    key = line.split('.translation(')[-1].split(chr(34))[1]
    assert 'STConfig.' + name in consumers, 'Option has no runtime consumer: ' + name
    for lang in langs:
        assert key in lang and key + '.tooltip' in lang, 'Untranslated: ' + key
    fields.append(name)
assert len(fields) == 59 and len(fields) == len(set(fields))
assert 'STConfig.register(container)' in (j / 'ShortcutTerminal.java').read_text()
factory = (j / 'event/ClientGuiHandler.java').read_text()
assert 'IConfigScreenFactory.class' in factory and 'ConfigurationScreen::new' in factory
assert '!server.isDedicatedServer()' in (j / 'event/PlayerJoinHandler.java').read_text()
assert 'if (mc.hasSingleplayerServer()) return;' in (j / 'client/ClientPayloadHandler.java').read_text()
print('CONFIG AUDIT PASS: 59 live options, bilingual labels and tooltips, native UI, singleplayer sync guard')
