"""Bundle the owner's original AMW JAR through NeoForge Jar-in-Jar."""
from pathlib import Path
import hashlib,json,sys,zipfile
flight,amw,out=map(Path,sys.argv[1:])
assert out.resolve() not in (amw.resolve(),flight.resolve())
data=amw.read_bytes()
assert hashlib.sha256(data).hexdigest()=='2a400c54c695cccf6898ba9407eabc36facd12b9361123f2a17941d9ec9adcbb'
name='META-INF/jarjar/AcceleratedMcWarfare-1.0.5.jar'
meta={'jars':[{'identifier':{'group':'ru.player','artifact':'cruisemissiles'},'version':{'range':'[1.0.5]','artifactVersion':'1.0.5'},'path':name,'isObfuscated':False}]}
with zipfile.ZipFile(flight) as src,zipfile.ZipFile(out,'w',zipfile.ZIP_DEFLATED) as z:
 assert 'META-INF/jarjar/metadata.json' not in src.namelist()
 for k in src.namelist():z.writestr(k,src.read(k))
 z.writestr(name,data,compress_type=zipfile.ZIP_STORED)
 z.writestr('META-INF/jarjar/metadata.json',json.dumps(meta))
with zipfile.ZipFile(out) as z:
 assert z.read(name)==data and z.testzip() is None
print(out,out.stat().st_size)
