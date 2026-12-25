from reportlab.pdfgen.canvas import Canvas
from reportlab.lib.utils import simpleSplit
from reportlab.lib.colors import HexColor
from reportlab.pdfbase.pdfmetrics import stringWidth
from pypdf import PdfReader,PdfWriter
from pathlib import Path
import re,io,json,pypdfium2 as pdf
from PIL import Image
root=Path('tmp/pdfs')
routes=(root/'routes.txt').read_text().strip().split('\n@')
api=set()
for f in Path('src/main/java/com/inetz/googlesheetleadsync/controller').glob('*.java'):
 s=f.read_text(encoding='utf8')
 base=re.search(r'@RequestMapping\("([^"]+)',s)[1]
 for verb,args in re.findall(r'@(Get|Patch|Delete|Post|Put)Mapping(\([^)]*\))?',s):
  m=re.search('"([^"]+)"',args)
  api.add(verb.upper()+' '+base+(m[1] if m else ''))
keys=[l.split('|')[0] for r in routes for l in r.splitlines()[1:] if not l.startswith('+')]
print(len(api),api-set(keys),set(keys)-api)
assert len(api)==len(keys)==53 and set(keys)==api
base=PdfReader('output/pdf/GoogleSheetLeadSync-Beginner-Guide.pdf')
assert len(base.pages)==12
w=PdfWriter(); navy='#123048';teal='#00766C';gray='#496277';pale='#E7F4F2'
def txt(x,y,t,n=11,f='Helvetica',col=navy):
 assert x+stringWidth(t,f,n)<563,(i,t)
 c.setFillColor(HexColor(col));c.setFont(f,n);c.drawString(x,y,t)
def box(x,y,a,b,col):
 c.setFillColor(HexColor(col));c.roundRect(x,y,a,b,4,stroke=0,fill=1)
def para(t,x=46,width=501,n=11.5,f='Helvetica',col=navy):
 global y
 for line in simpleSplit(t,f,n,width):
  txt(x,y,line,n,f,col);y-=n+4
def extra(a,b):
 global y
 txt(46,y,a,13,'Helvetica-Bold',teal);y-=20;para(b);y-=14
def start(title,sub):
 global y
 txt(46,798,'GOOGLE SHEET LEAD SYNC     /     MODULES AND API REFERENCE',9.5,'Helvetica-Bold',teal)
 txt(46,752,title,24,'Helvetica-Bold')
 y=724;para(sub);y-=14
def footer():
 c.setStrokeColor(HexColor('#CBDCD9'));c.line(46,55,549,55)
 txt(46,34,'GoogleSheetLeadSync   /   Java 17 + Spring Boot   /   Root project',9)
for i in range(1,31):
 buf=io.BytesIO();c=Canvas(buf,pagesize=(595,842));y=700
 if i<=12:
  box(480,26,78,21,'#FFFFFF')
  if i==1:
   box(46,76,503,29,pale);txt(57,86,'13-30',11,'Helvetica-Bold',teal);txt(111,86,'Module directory and all 53 API routes with inputs and outputs',11,'Helvetica-Bold')
 else:
  footer()
  if i==13:
   start('Which modules are in this project?','The root application has 11 controller classes. They expose 53 distinct HTTP method and path combinations. Select a row to go to its examples.')
   for pg,name,count,what in [(15,'Authentication',3,'Sign in, renew access and log out.'),(16,'User administration',6,'Create, inspect and manage staff accounts.'),(18,'Lead management',13,'Add, import, find, edit and transfer enquiries.'),(22,'Follow-ups',11,'Schedule calls, review queues and record outcomes.'),(25,'Team dashboard',2,'Compare lead totals and sources.'),(25,'Counsellor dashboard',3,'Read team or personal performance.'),(26,'Analytics filters',2,'Discover fields and filter report rows.'),(27,'Email templates',3,'Manage saved messages and their schedules.'),(28,'Gmail delivery and history',7,'Send messages and check delivery records.'),(30,'AI assistant',1,'Ask a question about lead data.'),(30,'Lead rating',2,'Score a lead and find high-priority enquiries.')]:
    box(46,y-25,503,41,pale);txt(57,y,'p. '+str(pg),10,'Helvetica-Bold',teal);txt(103,y,name,11.5,'Helvetica-Bold');txt(103,y-15,what,10.5);txt(490,y,str(count)+' API'+('s' if count>1 else ''),10,'Helvetica-Bold',teal);y-=47
   y-=2;extra('Where do the other features fit?','The scheduler runs automatically. Security checks requests, repositories access MySQL and the Excel reader processes workbooks. These components support the modules above. Page 14 explains how to try a request.')
  elif i==14:
   start('How to read the API examples','Each entry shows a method, a path, who can use it, what to send and what comes back. The examples use fictional values. They are based on code review, not live responses.')
   extra('1    Build the URL','In Postman, choose GET. Add the path to http://localhost:8081 and replace {id} with a real number. For lead 42, use the URL below. A path value belongs in the address. Query fields such as page and size go in Params.')
   box(46,y-9,503,32,navy);txt(58,y+2,'GET  http://localhost:8081/api/leads/42',12,'Courier-Bold','#FFFFFF');y-=37
   extra('2    Check the access label','Admin means ADMIN or SUPER_ADMIN. Staff also includes COUNSELLOR. Counsellor means that role only. A permission label such as LEAD_VIEW means admins can use the route and counsellors need the named permission. Access to the specific record is still checked where applicable.')
   extra('3    Choose the input format','For protected routes use Authorization > Bearer Token. For JSON choose Body > raw > JSON. For files choose Body > form-data. Leave Body empty when no body is listed. Cookies and webhook headers are explained on pages 15 and 21.')
   extra('4    Read the HTTP status and the response','Most examples show only selected fields from data. The number before the example is the HTTP status. Here is the usual response structure for a successful request.')
   box(46,y-80,503,97,navy)
   for line in ['{','  "success": true, "message": "Lead fetched successfully",','  "data": {"id": 42, "name": "Riya Demo"},','  "timestamp": "2026-12-24T10:30:00"','}']:
    txt(57,y,line,10.7,'Courier','#FFFFFF');y-=16
   y-=24;para('Braces describe one object. Square brackets hold a list. A paged list puts rows in content. A 201 means created. A 204 has no body. For errors see page 12. For paged results, the exact metadata can vary with Spring configuration.')
  else:
   head,*rows=routes[i-15].splitlines();title,source,intro=head.split('|');start(title,intro)
   compact=len(rows)>=5
   for row in rows:
    if row.startswith('+'):extra(*row[1:].split('|'));continue
    key,action,role,inp,out,note=row.split('|')
    if out[4:5] in ['{','[']:json.loads(out[4:])
    box(46,y-8,503,26,navy);txt(55,y+1,key,10.4,'Courier-Bold','#FFFFFF');y-=26
    txt(46,y,action,11.6,'Helvetica-Bold');txt(365,y,'Access   '+role,9.5,'Helvetica-Bold',teal);y-=18
    for label,val in [('INPUT',inp),('OUTPUT',out),('TIP',note)]:
     txt(46,y,label,9,'Helvetica-Bold',teal)
     val=re.sub(r',(?=")',', ',val)
     para(val,103,445,10.1 if compact else 10.8,'Helvetica',gray if label=='TIP' else navy);y-=3
    y-=12 if compact else (17 if len(rows)==4 else 31)
   txt(46,65,source,9,'Helvetica-Oblique',gray)
 txt(492,34,'%02d  /  30'%i,9)
 c.save();overlay=PdfReader(buf).pages[0]
 if i<=12:
  pg=base.pages[i-1];pg.merge_page(overlay);w.add_page(pg)
 else:w.add_page(overlay)
 if i<=12: w.add_outline_item(base.outline[i-1].title,i-1)
 if i>12: print(i,round(y));w.add_outline_item(title if i>14 else ['Module directory','How to read API examples'][i-13],i-1)
from pypdf.annotations import Link
from pypdf.generic import NameObject,ArrayObject
w.pages[0][NameObject("/Annots")]=ArrayObject()
for k,p in enumerate([2,3,5,7,8,9,10,11,12]):
 w.add_annotation(0,Link(rect=(46,522-38*k,549,556-38*k),target_page_index=p-1))
w.add_annotation(0,Link(rect=(46,76,549,105),target_page_index=12))
for k,p in enumerate([15,16,18,22,25,25,26,27,28,30,30]):
 y=724-2*15.5-14-47*k;w.add_annotation(12,Link(rect=(46,y-25,549,y+16),target_page_index=p-1))

w.add_metadata({'/Title':'GoogleSheetLeadSync | Beginner guide and API reference'})
dest='output/pdf/GoogleSheetLeadSync-Complete-Guide.pdf'
w.write(dest)
d=pdf.PdfDocument(dest)
for a in range(0,30,15):
 sheet=Image.new('RGB',(5*268,3*379),'white')
 for k in range(15):
  im=d[a+k].render(scale=.45).to_pil();sheet.paste(im,(k%5*268,k//5*379))
 sheet.save(root/('view%d.png'%a))
