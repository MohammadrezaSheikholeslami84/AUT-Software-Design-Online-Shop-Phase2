#!/usr/bin/env python3
"""Generate editable DOT/SVG diagrams and implementation-level class sheets from compiled Java."""
from pathlib import Path
import html, re, subprocess, sys, textwrap
ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / 'docs/diagrams'
OUT.mkdir(exist_ok=True, parents=True)
CP = Path(sys.argv[1]) if len(sys.argv)>1 else ROOT/'target/classes'
PACKAGE='ir.ac.aut.onlineshop.'
classes = sorted('.'.join(f.relative_to(CP).with_suffix('').parts) for f in (CP/'ir/ac/aut/onlineshop').rglob('*.class') if not re.search(r'\$\d|AcceptanceTests|DesignContractTests',f.name))
if not classes: raise SystemExit('Compile main sources first; pass the class directory.')
raw=subprocess.check_output(['javap','-p','-classpath',str(CP),*classes],text=True, encoding='utf-8')
blocks={}
for b in re.split(r'(?=Compiled from ")',raw):
    lines=b.splitlines()
    if len(lines)<3: continue
    head=lines[1]; match=re.search(r'\b(class|interface) (ir\.ac\.aut\.onlineshop\.[\w.$]+)',head)
    if not match: continue
    kind,fq=match.groups(); name=fq.split('.')[-1].replace('$','.')
    if 'extends java.lang.Enum' in head: kind='enumeration'
    elif 'extends java.lang.Record' in head: kind='record'
    def short(x):
        x=re.sub(r'(?:ir\.ac\.aut\.onlineshop\.(?:model\.|service\.|cli\.)?|(?:java|javax)\.[\w.]+\.)','',x)
        return x.replace('$','.')
    fields=[]; methods=[]
    for l in lines[2:]:
        l=l.strip().rstrip(';')
        if not l or l=='}' or '$' in l.split('(')[0].split()[-1] and ('lambda$' in l or '$assertionsDisabled' in l or '$VALUES' in l or '$values' in l) or l=='static {}': continue
        if l.startswith('static {}'): continue
        vis='~';
        for v, sym in [('public','+'),('private','-'),('protected','#')]:
            if l.startswith(v+' '): vis=sym; l=l[len(v)+1:];break
        static='static ' in l.split('(')[0]; final='final ' in l.split('(')[0]
        l=re.sub(r'^(?:(?:static|final|abstract|synchronized|native) )+','',l)
        if '(' in l:
            left,args=l.split('(',1); args,_,tail=args.partition(')'); toks=left.split(' ')
            n=short(toks[-1]); typ=short(' '.join(toks[:-1]));
            # omit compiler bridge compareTo(Object) for the Money record
            if name=='Money' and n=='compareTo' and args=='java.lang.Object':continue
            msg=f'{vis} {n}({short(args)})'+(f': {typ}' if typ else '')
            if tail.startswith(' throws '): msg+=' throws '+short(tail[8:])
            methods.append(msg+(' {static}' if static else ''))
        else:
            typ,_,n=l.rpartition(' ')
            if kind=='enumeration' and short(typ)==name: fields.append(n); continue
            fields.append(f'{vis} {n}: {short(typ)}'+(' {static}' if static else '')+(' {readOnly}' if final else ''))
    blocks[name]=(kind,fields,methods)
# DOT common styles. UML edges use explicit navigability / realization / aggregation.
BASE='''graph [bgcolor="white", pad="0.18", nodesep="0.37", ranksep="0.52", fontname="DejaVu Sans", fontsize=13];
node [shape=box, style="filled", fillcolor="#f0f5fa", color="#315775", fontname="DejaVu Sans", fontsize=12, margin="0.16,0.1"];
edge [color="#36536b", fontname="DejaVu Sans", fontsize=10, arrowsize=0.75];\n'''
def dot(name, body):
    path=OUT/(name+'.dot'); path.write_text('digraph G {\n'+BASE+body+'\n}\n', encoding='utf-8'); subprocess.run(['dot','-Tsvg',str(path),'-o',str(OUT/(name+'.svg'))],check=True)
def nodes(names, extra=''):
    return "\n".join('"%s" [label="%s%s" %s];' % (n, "«interface»\\n" if blocks.get(n,(None,))[0]=="interface" else "",n,extra) for n in names)
# Association diagrams use role labels for references by id (not Java object fields).
dot('class-domain-identity', '''rankdir=LR;
User [label="«entity»\\nUser"]; Address [label="«entity»\\nAddress"]; Session [label="«entity»\\nSession"]; ShoppingCart [label="«entity»\\nShoppingCart"]; Order [label="«entity»\\nOrder"]; AddressDetails [label="«value object»\\nAddressDetails"]; Role [label="«enumeration»\\nRole"]; RecoveryChallenge [label="«record»\\nRecoveryChallenge"];
User -> Address [dir=both,arrowtail=diamond,arrowhead=none,taillabel="1",headlabel="0..*",label="addresses"];
Address -> AddressDetails [taillabel="0..*",headlabel="1",label="details"];
User -> ShoppingCart [arrowhead=none,taillabel="1",headlabel="1",label="ownerId"];
User -> Session [arrowhead=none,taillabel="1",headlabel="0..*",label="userId"];
User -> Order [arrowhead=none,taillabel="1",headlabel="0..*",label="customerId"];
User -> RecoveryChallenge [arrowhead=none,taillabel="1",headlabel="0..*",label="userId"];
User -> Role [style=dashed,label="role"];
Order -> AddressDetails [taillabel="0..*",headlabel="0..1",label="shippingAddress\\n(snapshot)"];
''')
dot('class-domain-commerce','''rankdir=LR;
Category [label="«entity»\\nCategory"]; Product [label="«entity»\\nProduct"]; CartLine [label="«value object»\\nCartLine"]; OrderLine [label="«value object»\\nOrderLine"]; Money [label="«value object»\\nMoney"]; Order [label="«entity»\\nOrder"]; ShoppingCart [label="«entity»\\nShoppingCart"]; PaymentAttempt [label="«entity»\\nPaymentAttempt"]; Review [label="«entity»\\nReview"]; Rating [label="«record»\\nRating"]; InventoryChange [label="«record»\\nInventoryChange"]; User [label="«entity»\\nUser"];
Category -> Product [arrowhead=none,taillabel="1",headlabel="0..*",label="categoryId"];
ShoppingCart -> CartLine [dir=both,arrowtail=diamond,arrowhead=none,taillabel="1",headlabel="0..*",label="lines"];
Order -> OrderLine [dir=both,arrowtail=diamond,arrowhead=none,taillabel="1",headlabel="1..*",label="lines"];
Order -> PaymentAttempt [arrowhead=none,taillabel="1",headlabel="0..*",label="orderId"];
CartLine -> Product [arrowhead=none,taillabel="0..*",headlabel="1",label="productId"];
OrderLine -> Product [arrowhead=none,taillabel="0..*",headlabel="1",label="productId"];
Product -> Review [arrowhead=none,taillabel="1",headlabel="0..*",label="productId"];
Product -> Rating [arrowhead=none,taillabel="1",headlabel="0..*",label="productId"];
User -> Review [arrowhead=none,taillabel="1",headlabel="0..*",label="authorId"];
User -> Rating [arrowhead=none,taillabel="1",headlabel="0..*",label="customerId"];
Product -> InventoryChange [arrowhead=none,taillabel="1",headlabel="0..*",label="productId"];
Product -> Money [style=dashed,label="price"];
CartLine -> Money [style=dashed,label="unitPrice"];
OrderLine -> Money [style=dashed,label="unitPrice"];
Order -> Money [style=dashed,label="amount"];
PaymentAttempt -> Money [style=dashed,label="requestedAmount"];
''')
services=['AccountService','RecoveryService','AccessControl','CatalogService','ProductSorter','CartService','OrderService','InventoryService','PaymentService','ReviewService','StoreApplication','ConsoleApp','GuestMenu','CustomerMenu','AccountMenu','CatalogMenu','CartMenu','OrderMenu','PaymentMenu','AdminMenu','Terminal','Main','ContactDirectory','PasswordHasher','Pbkdf2PasswordHasher','PaymentGateway','SimulatedPaymentGateway']
dot('class-services','''rankdir=TB;\n'''+nodes(services)+'''
Main -> StoreApplication [style=dashed,label="creates"]; Main -> ConsoleApp [style=dashed,label="creates"]; ConsoleApp -> StoreApplication [style=dashed,label="uses to wire menus"];
StoreApplication -> {AccountService CatalogService CartService OrderService InventoryService PaymentService ReviewService PaymentGateway} [label="1",fontsize=9];
StoreApplication -> SimulatedPaymentGateway [style=dashed,label="default sandbox"];
ConsoleApp -> {AccountMenu GuestMenu CustomerMenu AdminMenu};
ConsoleApp -> {CatalogMenu CartMenu OrderMenu PaymentMenu Terminal} [style=dashed,label="creates"];
PaymentMenu -> PaymentService; PaymentMenu -> SimulatedPaymentGateway [label="sandbox only"];
AccountService -> RecoveryService [label="recovery"]; AccountService -> AccessControl; RecoveryService -> AccessControl;
AccountService -> ContactDirectory [style=dashed]; RecoveryService -> ContactDirectory [style=dashed];
AccountService -> PasswordHasher; RecoveryService -> PasswordHasher;
Pbkdf2PasswordHasher -> PasswordHasher [style=dashed,arrowhead=empty,label="realizes"];
CatalogService -> AccessControl; CatalogService -> ProductSorter;
CartService -> AccessControl; CartService -> CatalogService;
OrderService -> {AccessControl CartService CatalogService InventoryService}; InventoryService -> {AccessControl CatalogService};
ReviewService -> {AccessControl CatalogService}; PaymentService -> {OrderService InventoryService PaymentGateway};
SimulatedPaymentGateway -> PaymentGateway [style=dashed,arrowhead=empty,label="realizes"];
''')
portpairs=[('AccessControl','AccessControlData'),('AccountService','AccountData'),('RecoveryService','RecoveryData'),('CartService','CartData'),('CatalogService','CatalogData'),('InventoryService','InventoryData'),('OrderService','OrderData'),('PaymentService','PaymentData'),('ReviewService','ReviewData')]
dot('class-storage','rankdir=LR; graph [ranksep=0.85,nodesep=0.22];\n'+nodes([s for s,p in portpairs])+ '\n'+nodes([p for s,p in portpairs])+ '\nInMemoryStore [label="InMemoryStore\\n(private Maps / List)",fillcolor="#e1f0ed"];\n{rank=same;'+ ';'.join(s for s,p in portpairs)+';}\n{rank=same;'+ ';'.join(p for s,p in portpairs)+';}\n'+'\n'.join(f'{s} -> {p} [label="data"] ; {p} -> InMemoryStore [style=dashed,dir=back,arrowtail=empty];' for s,p in portpairs))
dot('object-paid-order','''rankdir=LR; node [shape=plain];
'''+ '\n'.join(f'{n} [label=<<TABLE BORDER="1" CELLBORDER="0" CELLSPACING="0" CELLPADDING="7" COLOR="#315775"><TR><TD BGCOLOR="#deebf6"><U>{head}</U></TD></TR><HR/><TR><TD ALIGN="LEFT">'+ '<BR ALIGN="LEFT"/>'.join(html.escape(x) for x in attrs)+'</TD></TR></TABLE>>];' for n,head,attrs in [
('u','alice : User',['id = U1','fullName = Alice','role = CUSTOMER','active = true']),('s','login : Session',['token = S1','userId = U1','active = true']),('a','home : Address',['id = A1','defaultAddress = true']),('d','homeDetails : AddressDetails',['city = Tehran','label = Home']),('c','cart : ShoppingCart',['ownerId = U1','lines = {}']),('p','book : Product',['id = P1','price = 20.50','categoryId = C1','stock = 3','active = true']),('cat','books : Category',['id = C1','name = Books','active = true']),('o','order : Order',['id = O1','customerId = U1','amount = 41.00','status = PAID','stockReserved = false']),('l','item : OrderLine',['productId = P1','quantity = 2','unitPrice = 20.50']),('pay','payment : PaymentAttempt',['orderId = O1','gatewayReference = G1','requestedAmount = 41.00','status = SUCCEEDED'])])+'''
u -> s [arrowhead=none,label="userId"]; u -> a [arrowhead=none,label="addresses"]; a -> d [arrowhead=none,label="details"]; u -> c [arrowhead=none,label="ownerId"]; u -> o [arrowhead=none,label="customerId"]; o -> d [arrowhead=none,label="shippingAddress"]; o -> l [arrowhead=none,label="lines"]; l -> p [arrowhead=none,label="productId"]; p -> cat [arrowhead=none,label="categoryId"]; o -> pay [arrowhead=none,label="orderId"];
''')
# Actions, decisions, merges and final nodes; labels are actual method or decision semantics.
dot('activity-checkout','''rankdir=TB; graph [ranksep=0.24,nodesep=0.25]; node [shape=box,style="rounded,filled",fontsize=13,margin="0.12,0.06"]; start [shape=circle,label="",width=.18,height=.18,fillcolor="#1e3449",fixedsize=true]; end [shape=doublecircle,label="",width=.23,height=.23,fillcolor="#1e3449",fixedsize=true];
view [label="CLI: printCart(); accounts.addresses()"]; address [shape=diamond,label="Has address?"]; noaddr [label="Show message; return to menu"]; draft [label="orders.beginCheckout()\\nValidate owner, cart, stock; refresh prices; save DRAFT"]; valid [shape=diamond,label="Valid cart and stock?"]; choose [label="orders.selectShippingAddress()\\nCheck owner and address"]; preview [label="orders.myOrder()\\nDisplay final payable amount"]; confirm [shape=diamond,label="Customer confirms?"]; cancel [label="orders.cancelMyOrder()\\nCancel draft; retain cart"]; recheck [label="orders.confirmCheckout()\\nRecheck cart snapshot and current price"]; available [shape=diamond,label="Valid and reservable?"]; reserve [label="inventory.reserve()\\nPrevalidate all lines; decrease stock; audit"]; pending [label="order.markAwaitingPayment(); cart.clear()\\nDisplay confirmed order"]; error [label="CLI catches validation / domain error\\nNo partial stock reservation"]; start->view->address; address->noaddr [label="[no]"]; noaddr->end; address->valid [label="[yes]"]; valid->draft [label="[yes]"]; valid->error [label="[no]"]; draft->choose->preview->confirm; choose->error [style=dashed,label="[invalid address]"]; confirm->cancel [label="[no]"]; cancel->end; confirm->recheck [label="[yes]"]; recheck->available; available->reserve [label="[yes]"]; available->error [label="[no]"]; reserve->pending->end; error->end;
''')
dot('activity-payment',r'''rankdir=TB;
node [shape=box,style="rounded,filled",fontsize=13];
start [shape=circle,label="",width=.18,height=.18,fillcolor="#1e3449",fixedsize=true];
end [shape=doublecircle,label="",width=.23,height=.23,fillcolor="#1e3449",fixedsize=true];
mode [shape=diamond,label="Payment action?"];
req [label="requestPayment(): check order ownership and status"];
exists [shape=diamond,label="Pending attempt exists?"];
stock [shape=diamond,label="Stock reserved?"];
reserve [label="inventory.reserve(order)"];
gateway [label="gateway.request(orderId, amount)"];
unique [shape=diamond,label="Reference already used?"];
rollback [label="If reserved by this request, release stock\nRethrow without saving an attempt"];
save [label="Create and save PENDING PaymentAttempt"];
show [label="Display gateway reference and amount"];
sim [shape=diamond,label="Simulate settlement?"];
set [label="simulateSettlement(reference, approved)"];
refresh [label="refreshMyPayment(): verify ownership and reference"];
verify [label="verifyGatewayResult(): find attempt"];
terminal [shape=diamond,label="Already terminal?"];
check [label="gateway.verify(reference)"];
settled [shape=diamond,label="Settled?"];
missing [shape=diamond,label="Approved without a verified amount?"];
pending [label="Reject incomplete approval\nKeep attempt PENDING and stock reserved"];
approved [shape=diamond,label="Approved, both amounts match,\norder pending and stock reserved?"];
pay [label="order.markPaid()\npayment.finish(SUCCEEDED)"];
fail [label="inventory.release(order, FAILED_PAYMENT_RELEASE)\npayment.finish(FAILED)"];
result [label="Return and display PaymentView"];
error [label="Show error and return to menu"];
start -> mode;
mode -> req [label="[request]"];
mode -> refresh [label="[refresh]"];
req -> exists;
req -> error [style=dashed,label="[invalid]"];
exists -> show [label="[yes]"];
exists -> stock [label="[no]"];
stock -> gateway [label="[yes]"];
stock -> reserve [label="[no]"];
reserve -> gateway;
reserve -> error [style=dashed,label="[cannot reserve]"];
gateway -> unique [label="[returned reference]"];
gateway -> rollback [style=dashed,label="[gateway rejects request]"];
unique -> rollback [label="[yes]"];
unique -> save [label="[no]"];
rollback -> error;
save -> show -> sim;
sim -> end [label="[no]"];
sim -> set [label="[approve / decline]"];
set -> verify;
refresh -> verify;
refresh -> error [style=dashed,label="[invalid]"];
verify -> terminal;
terminal -> result [label="[yes]"];
terminal -> check [label="[no]"];
check -> settled;
settled -> result [label="[no]"];
settled -> missing [label="[yes]"];
missing -> pending [label="[yes]"];
pending -> error;
missing -> approved [label="[no]"];
approved -> pay [label="[yes]"];
approved -> fail [label="[no]"];
pay -> result;
fail -> result;
fail -> error [style=dashed,label="[release fails before finish]"];
result -> end;
error -> end;
''')
dot('component','''rankdir=LR; node [shape=component,fontsize=13];
Main [label="«component»\\nBootstrap\\nMain / StoreApplication"]; CLI [label="«component»\\nCLI / Presentation\\nConsoleApp and menus"]; App [label="«component»\\nApplication Services\\nAccount, Catalog, Cart, Order,\\nInventory, Payment, Review, Recovery"]; Domain [label="«component»\\nDomain Model\\nEntities / value objects / enums"]; Ports [shape=box,label="«interface»\\nClient-owned data contracts\\n(9 interfaces)"]; Memory [label="«component»\\nIn-memory adapter\\nInMemoryStore"]; GatewayPort [shape=box,label="«interface»\\nPaymentGateway"]; Gateway [label="«component»\\nSimulatedPaymentGateway"]; HasherPort [shape=box,label="«interface»\\nPasswordHasher"]; Hasher [label="«component»\\nPBKDF2 hasher"];
Main -> CLI [style=dashed,label="creates"]; Main -> App [style=dashed,label="wires"]; Main -> Memory [style=dashed,label="creates"]; Main -> Gateway [style=dashed,label="default sandbox"]; Main -> GatewayPort [style=dashed,label="accepts"]; Main -> Hasher [style=dashed,label="creates"];
CLI -> App [style=dashed,label="calls use cases"]; CLI -> Domain [style=dashed,label="input / output types"]; CLI -> Gateway [style=dashed,label="sandbox simulation only"]; App -> Domain [style=dashed,label="uses"]; App -> Ports [style=dashed,label="requires"]; Memory -> Ports [style=dashed,arrowhead=empty,label="realizes"]; Memory -> Domain [style=dashed,label="stores"];
App -> GatewayPort [style=dashed,label="requires"]; Gateway -> GatewayPort [style=dashed,arrowhead=empty,label="realizes"]; App -> HasherPort [style=dashed,label="requires"]; Hasher -> HasherPort [style=dashed,arrowhead=empty,label="realizes"];
''')
dot('deployment','''rankdir=TB; node [shape=box];
subgraph cluster_host {label="«device»  Developer / user computer"; color="#315775"; style="rounded"; terminal [label="«execution environment»\\nTerminal / console",fillcolor="#ecf4fa"]; subgraph cluster_jvm {label="«execution environment»  Java 17+ JVM"; color="#7293ac"; style="rounded"; artifact [shape=note,label="«artifact»\\nonline-shop classes / Maven JAR\\nMain, CLI, Model, Service"]; heap [label="«execution environment resource»\\nJVM heap\\nInMemoryStore Maps and List\\nSimulatedPaymentGateway Maps"]; artifact->heap [label="reads / writes in process"]; } terminal->artifact [label="stdin / stdout (local)",dir=both]; }
user [shape=plaintext,label="User\\n(customer / admin)"]; user->terminal [dir=both,label="keyboard / display"];
''')
# Draw detailed class diagrams with exact field/method type lists extracted from javap.
# Signature wrapping is deliberately limited to whitespace/commas and does not shorten names.
def wrap_line(s, width=72):
    return textwrap.wrap(s,width=width,break_long_words=True,break_on_hyphens=False,subsequent_indent='    ') or ['']
def esc(s):return html.escape(str(s),quote=True)
def svg_text(x,y,s,fs=13,weight='normal',anchor='start',color='#1c344a',family='DejaVu Sans Mono'):
    return f'<text x="{x}" y="{y}" font-family="{family}" font-size="{fs}" font-weight="{weight}" text-anchor="{anchor}" fill="{color}">{esc(s)}</text>'
def svg_document(content, w=1120, h=700):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" '
            f'viewBox="0 0 {w} {h}"><rect width="100%" height="100%" fill="white"/>'
            f'{content}</svg>')

def svg_out(name, content, w=1120, h=700):
    (OUT/(name+'.svg')).write_text(svg_document(content, w, h), encoding='utf-8')
def boxinfo(name):
    kind,fields,methods=blocks[name]; fs=12.1; width=74
    f=[l for line in fields for l in wrap_line(line,width)] or ['—']; m=[l for line in methods for l in wrap_line(line,width)] or ['—']
    return kind,f,m,63+14*(len(f)+len(m))
def classbox(name,x,y,w=550):
    kind,f,m,h=boxinfo(name); top=42; c=f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="4" fill="#f9fbfd" stroke="#315775" stroke-width="1.1"/><rect x="{x}" y="{y}" width="{w}" height="{top}" fill="#dbe9f4"/>'
    c+=svg_text(x+w/2,y+15,'«'+kind+'»',10,anchor='middle',family='DejaVu Sans')+svg_text(x+w/2,y+33,name,14,'bold','middle',family='DejaVu Sans')
    yy=y+top+14
    for l in f: c+=svg_text(x+9,yy,l,11.5); yy+=14
    c+=f'<line x1="{x}" y1="{yy-5}" x2="{x+w}" y2="{yy-5}" stroke="#91a8ba"/>'; yy+=8
    for l in m: c+=svg_text(x+9,yy,l,11.5); yy+=14
    return c,h
# Pack two columns, each with stacked class boxes. Larger classes get whole-height columns.
ordered=[]
for group in [['User','Address','AddressDetails','Role','Session','RecoveryChallenge','ShoppingCart','CartLine','Money','Product','Category','ProductDraft','ProductUpdate','ProductFilter','SortOption','Order','OrderLine','OrderStatus','PaymentAttempt','PaymentStatus','Review','Rating','InventoryChange','InventoryChangeReason','DomainException'],services+['PaymentGateway.GatewayResult'],[p for s,p in portpairs],['InMemoryStore','AccountService.Profile','CatalogService.CategoryView','CatalogService.ProductView','CartService.CartView','OrderService.OrderView','PaymentService.PaymentView','ReviewService.ReviewView','PaymentGateway.GatewayResult']]:
    ordered += [n for n in group if n in blocks and n not in ordered]
ordered += [n for n in blocks if n not in ordered]
detail_pages = []
col=0; y=12; parts=[]; maxh=0
for n in ordered:
    h=boxinfo(n)[3]
    if y+h>682 and y>12:
        col+=1;y=12
    if col>=2:
        detail_pages.append(svg_document(''.join(parts), h=max(700,maxh+20)))
        col=0;y=12;parts=[];maxh=0
    c,h=classbox(n,8+col*558,y,550);parts.append(c);y+=h+12;maxh=max(maxh,y)
if parts:
    detail_pages.append(svg_document(''.join(parts), h=max(700,maxh+20)))
(OUT/'class-inventory.txt').write_text('\n'.join(ordered)+'\n', encoding='utf-8')
# Sequence diagram: one paid checkout scenario across request and verification views.
# The activity diagrams describe the rejected, retry, pending and idempotent alternatives.
def sequence(name, participants, messages, notes=(), create=None, optional=None):
    width = max(1120, 178*len(participants)+36)
    xs = [90+i*(width-180)/(len(participants)-1) for i in range(len(participants))]
    height=90+len(messages)*35+50
    c='<defs><marker id="call" markerWidth="9" markerHeight="7" refX="8" refY="3.5" orient="auto"><path d="M0 0 L9 3.5 L0 7 z" fill="#315775"/></marker><marker id="return" markerWidth="9" markerHeight="7" refX="8" refY="3.5" orient="auto"><path d="M0 0 L9 3.5 L0 7" fill="none" stroke="#315775"/></marker></defs>'
    for i,(x,n) in enumerate(zip(xs,participants)):
        top=9 if create is None or create[0]!=i else 90+create[1]*35-20
        c+=f'<rect x="{x-81}" y="{top}" width="162" height="44" rx="3" fill="#e4eef7" stroke="#315775"/>'
        for j,l in enumerate(n.split("|")):c+=svg_text(x,top+17+j*15,l,11.5,"bold" if j==0 else "normal","middle",family="DejaVu Sans")
        c+=f'<line x1="{x}" y1="{top+44}" x2="{x}" y2="{height-12}" stroke="#8fa5b7" stroke-dasharray="5 5"/>'
    for i,(a,b,t,ret) in enumerate(messages):
        y=90+i*35; x1,x2=xs[a],xs[b]; dashed=' stroke-dasharray="5 4"' if ret else ''
        if optional is not None and i == optional[0]:
            left, right = min(x1, x2) - 25, max(x1, x2) + 25
            top = y - 34
            c += f'<rect x="{left}" y="{top}" width="{right-left}" height="53" fill="none" stroke="#315775"/>'
            c += (f'<path d="M{left} {top} h36 v12 l-6 6 h-30 z" '
                  'fill="#e4eef7" stroke="#315775"/>')
            c += svg_text(left+5, top+13, 'opt', 11, 'bold', family='DejaVu Sans')
            c += svg_text(left+43, top+13, f'[{optional[1]}]', 11, family='DejaVu Sans')
        if a==b:
            c+=f'<path d="M{x1} {y-8} h38 v18 h-38" fill="none" stroke="#315775" marker-end="url(#call)"/>'+svg_text(x1+43,y-10,t,11.0,family="DejaVu Sans")
        else:
            marker='return' if ret else 'call'
            end=x2-81 if create==(b,i) and x2>x1 else x2
            c+=f'<line x1="{x1}" y1="{y}" x2="{end}" y2="{y}" stroke="#315775" stroke-width="1.3"{dashed} marker-end="url(#{marker})"/>'
            for j,line in enumerate(textwrap.wrap(t, max(16,int(abs(end-x1)/6.8)),break_long_words=False)):
                c+=svg_text((x1+end)/2,y-7-13*(len(textwrap.wrap(t,max(16,int(abs(end-x1)/6.8)),break_long_words=False))-j-1),line,11,anchor="middle",family="DejaVu Sans")
    for y,t in notes:c+=svg_text(12,y,t,11,weight="bold",family="DejaVu Sans")
    svg_out(name,c,int(width),height)
sequence('sequence-payment-request', [
    'customer', 'cli|PaymentMenu', 'payments|PaymentService', 'inventory|InventoryService',
    'orders|OrderService', 'data|PaymentData', 'gateway|PaymentGateway', 'attempt|PaymentAttempt',
], [
    (0, 1, 'Choose payment request', False),
    (1, 2, 'requestPayment(token, orderId)', False),
    (2, 4, 'ownOrder(token, orderId)', False),
    (4, 2, 'owned Order [PENDING_PAYMENT]', True),
    (2, 5, 'listPayments()', False),
    (5, 2, 'no pending attempt for order', True),
    (2, 3, 'reserve(order)', False),
    (2, 6, 'request(order.id(), order.amount())', False),
    (6, 2, 'gateway reference', True),
    (2, 7, '«create» PaymentAttempt', False),
    (2, 5, 'savePayment(attempt)', False),
    (2, 1, 'PaymentView (PENDING)', True),
    (1, 0, 'Display reference and amount', True),
], create=(7, 9), optional=(6, 'order not reserved'))
sequence('sequence-payment', ['customer','cli|PaymentMenu','payments|PaymentService','data|PaymentData','gateway|SimulatedPaymentGateway','orders|OrderService','order|Order','attempt|PaymentAttempt'],[
 (0,1,'Choose gateway approval (sandbox)',False),(1,4,'simulateSettlement(ref, true)',False),(1,2,'verifyGatewayResult(ref)',False),(2,3,'findPayment(ref)',False),(3,2,'PaymentAttempt [PENDING]',True),(2,4,'verify(ref)',False),(4,2,'GatewayResult: settled, approved, amount',True),(2,5,'requireOrder(payment.orderId())',False),(5,2,'Order [PENDING_PAYMENT]',True),(2,2,'[exact amount; stock reserved]',False),(2,6,'markPaid()',False),(2,7,'finish(SUCCEEDED)',False),(2,1,'PaymentView (SUCCEEDED)',True),(1,0,'Display verified status',True)
])
# Render the dense logical graphs as page-optimized SVG views.
from layout_uml import commerce, services as layout_services, payment
commerce(); layout_services(); payment()
# Replace managed sheets only after diagram rendering succeeds.
current_detail_names = set()
for index, sheet in enumerate(detail_pages, start=1):
    name = f'class-detail-{index:02}.svg'
    (OUT/name).write_text(sheet, encoding='utf-8')
    current_detail_names.add(name)
for detail in OUT.glob('class-detail-*.svg'):
    if re.fullmatch(r'class-detail-[0-9]{2,}\.svg', detail.name) and detail.name not in current_detail_names:
        detail.unlink()
print(f'Generated {len(blocks)} production classifiers and {len(detail_pages)} class detail sheets.')
