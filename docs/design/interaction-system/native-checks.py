"""Native smoke checks against the isolated debug activity; never opens repositories."""
from pathlib import Path
import subprocess, re, xml.etree.ElementTree as ET, json
ROOT = Path(__file__).resolve().parent
PKG = 'com.adrian.minimallauncher'

def adb(*args):
    return subprocess.check_output(['adb', *args], timeout=30)

def tree():
    adb('shell','uiautomator','dump','/data/local/tmp/interaction-preview.xml')
    data=adb('shell','cat','/data/local/tmp/interaction-preview.xml')
    root=ET.fromstring(data)
    assert any(n.get('package') == PKG for n in root.iter('node')), 'Preview is not visible; stopped.'
    return list(root.iter('node'))

def tap_node(n):
    x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')))
    adb('shell','input','tap',str((x1+x2)//2),str((y1+y2)//2))

def tap(text):
    nodes=tree()
    n=next(n for n in nodes if n.get('text')==text or n.get('content-desc')==text)
    tap_node(n)

def capture(name):
    tree()
    (ROOT/f'{name}.png').write_bytes(adb('exec-out','screencap','-p'))

def has(text):
    return any(n.get('text')==text for n in tree())

adb('shell','am','start','-n',PKG+'/.DebugInteractionPreview')
assert has('Interacciones')
capture('controls')
tap_node([n for n in tree() if n.get('class')=='android.widget.EditText'][0])
adb('shell','input','text','remo')
adb('shell','input','keyevent','66')
assert has('Filtro: remo')
capture('search')
tap('Limpiar búsqueda')
assert has('Todos los resultados')
tap_node([n for n in tree() if n.get('class')=='android.widget.EditText'][1])
adb('shell','input','text','Prueba')
adb('shell','input','keyevent','4')
tap('Cerrar')
assert has('¿Descartar los cambios?')
capture('unsaved')
tap('Seguir editando')
assert has('Prueba')
tap('Guardar')
assert has('Guardado')
tap('Cerrar')
assert has('Salida permitida')
n=next(n for n in tree() if n.get('text')=='Registro de ejemplo')
x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')))
y=(y1+y2)//2
adb('shell','input','swipe','900',str(y),'100',str(y),'400')
assert has('Editar')
adb('shell','input','swipe','100',str(y),'900',str(y),'400')
assert has('¿Eliminar registro?')
capture('delete')
tap('Cancelar')
assert has('Registro de ejemplo')
(ROOT/'native-results.json').write_text(json.dumps({'search':'pass','clear':'pass','dirtyClose':'pass','keepDraft':'pass','save':'pass','swipeEdit':'pass','swipeDeleteConfirmation':'pass','cancelDelete':'pass'},indent=2))
tap('Terminar prueba')
print('Native interaction checks passed')
