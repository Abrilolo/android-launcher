"""Capture production Finance screens in the isolated in-memory fixture."""
from pathlib import Path
import subprocess, xml.etree.ElementTree as ET, re, time
OUT = Path(__file__).resolve().parent

def adb(*args):
    return subprocess.check_output(['adb', '-s', 'R5CX81FQBHN', *args], timeout=30)

def tree():
    adb('shell', 'uiautomator', 'dump', '/data/local/tmp/finance-colors.xml')
    root = ET.fromstring(adb('shell', 'cat', '/data/local/tmp/finance-colors.xml'))
    nodes = [n for n in root.iter('node') if n.get('package') == 'com.adrian.minimallauncher']
    assert nodes, 'Finance fixture is no longer visible'
    return nodes

def capture(name):
    tree()
    time.sleep(1)
    (OUT / (name + '.png')).write_bytes(adb('exec-out', 'screencap', '-p'))

def tap(label):
    node = next(n for n in tree() if n.get('text') == label or n.get('content-desc') == label)
    x1,y1,x2,y2 = map(int, re.findall(r'\d+', node.get('bounds')))
    adb('shell', 'input', 'tap', str((x1+x2)//2), str((y1+y2)//2))

assert any(n.get('text') == 'Datos de ejemplo · vista de desarrollo' for n in tree())
capture('today')
tap('Presupuesto')
capture('budget')
tap('Hoy')
tap('Registrar movimiento')
capture('register')
# Clean editor: no fields or records changed.
adb('shell', 'input', 'keyevent', '4')
tree()
print('Captured Today, Budget and Register; returned from clean editor.')
