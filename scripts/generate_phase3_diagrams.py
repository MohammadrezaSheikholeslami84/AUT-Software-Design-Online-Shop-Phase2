#!/usr/bin/env python3
"""Writes the phase-three architecture diagrams (DOT sources and SVG) with Graphviz.

Usage (from the project root):  python3 scripts/generate_phase3_diagrams.py
The wiring diagram is derived from the constructor calls in bootstrap/StoreApplication.java.
"""
import pathlib
import re
import subprocess

ROOT = pathlib.Path(__file__).resolve().parent.parent
OUT = ROOT / "docs" / "phase3" / "diagrams"
BOOT = ROOT / "src/main/java/ir/ac/aut/onlineshop/bootstrap/StoreApplication.java"
STYLE = ('graph [fontname="Helvetica", fontsize=11, bgcolor="white"];\n'
         'node [fontname="Helvetica", fontsize=10, shape=box, style="rounded,filled", '
         'fillcolor="#eef4f9", color="#315775"];\n'
         'edge [fontname="Helvetica", fontsize=9, color="#315775"];\n')


def write(name, body):
    OUT.mkdir(parents=True, exist_ok=True)
    dot = OUT / f"{name}.dot"
    dot.write_text(f"digraph {name.replace('-', '_')} {{\n{STYLE}{body}\n}}\n", encoding="utf-8")
    subprocess.run(["dot", "-Tsvg", str(dot), "-o", str(OUT / f"{name}.svg")], check=True)


def layers():
    write("layers", '''rankdir=TB; nodesep=0.5; ranksep=0.55;
bootstrap [label="«composition root»\\nbootstrap\\nStoreApplication, Main", fillcolor="#f3ead9"];
controller [label="Controller layer — controller\\nConsoleApp, GuestMenu, CustomerMenu, AdminMenu\\nAccount-, Catalog-, Cart-, Order-, Payment-, InventoryController\\nTerminal (input form checks)"];
service [label="Service layer — service\\nAccountService, RecoveryService, AccessControl, CatalogService,\\nCartService, OrderService, InventoryService, PaymentService, ReviewService\\nPaymentGateway, PasswordHasher (ports)"];
repository [label="Repository contracts — repository\\n11 «interface» *Repository + DataAccessException"];
memory [label="Repository implementation — repository.memory\\n11 InMemory*Repository", fillcolor="#e1f0ed"];
model [label="Domain model — model\\nentities, value objects, enums", fillcolor="#f4f4f4"];
controller -> service [label="calls"];
service -> repository [label="uses contracts"];
memory -> repository [style=dashed, arrowhead=empty, label="implements"];
controller -> model [style=dotted]; service -> model [style=dotted];
repository -> model [style=dotted]; memory -> model [style=dotted];
bootstrap -> controller [style=dashed, label="creates"];
bootstrap -> service [style=dashed, label="injects repositories"];
bootstrap -> memory [style=dashed, label="creates one each"];
{rank=same; repository; memory;}''')


def wiring():
    source = BOOT.read_text(encoding="utf-8")
    variables = dict(re.findall(r"(\w+Repository) (\w+) = new InMemory\w+\(\);", source))
    variables = {var: kind for kind, var in variables.items()}
    services = re.findall(r"(?:\w+ )?(\w+) = new (\w+Service|AccessControl)\(([^;]*)\);", source,
                          re.S)
    lines = ["rankdir=LR; nodesep=0.18; ranksep=1.3;"]
    for var, kind in variables.items():
        lines.append(f'{kind} [label="{kind}\\n(one InMemory instance)", fillcolor="#e1f0ed"];')
    for _, service, args in services:
        lines.append(f'{service} [fillcolor="#eef4f9"];')
        for arg in re.findall(r"\w+", args):
            if arg in variables:
                lines.append(f"{service} -> {variables[arg]};")
    write("wiring", "\n".join(lines))


def request_flow():
    write("request-add-to-cart", '''rankdir=LR; nodesep=0.3;
user [shape=oval, label="Customer\\n(console)", fillcolor="#ffffff"];
ctl [label="CartController.show\\nreads product ID and quantity\\nrejects \\"two\\": must be a whole number"];
svc [label="CartService.addProduct\\nAccessControl: signed-in customer\\nCatalogService: product available\\nrule: 1 ≤ quantity ≤ stock"];
cartRepo [label="CartRepository\\nfindByOwnerId / save", fillcolor="#e1f0ed"];
prodRepo [label="ProductRepository\\nfindById", fillcolor="#e1f0ed"];
user -> ctl [label="1 input"];
ctl -> svc [label="2 addProduct(session, id, qty)"];
svc -> prodRepo [label="3 lookup"];
svc -> cartRepo [label="4 load, 5 save"];
svc -> ctl [style=dashed, label="6 result / DomainException"];
ctl -> user [style=dashed, label="7 cart or error message"];''')


if __name__ == "__main__":
    layers()
    wiring()
    request_flow()
    print("Wrote", ", ".join(sorted(p.name for p in OUT.glob("*.svg"))))
