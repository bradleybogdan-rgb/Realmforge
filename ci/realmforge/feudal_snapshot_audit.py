#!/usr/bin/env python3
"""Read-only audit of real Realmforge saved kingdom SNBT feudal relationships."""
import argparse
import json
import re
from pathlib import Path

UUID=re.compile(r'^[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}$',re.I)

def field(snbt,key):
    # Scan only root-level fields; nested NBT fields can share the same name.
    depth=0
    quote=False
    escape=False
    start=0
    for i,ch in enumerate(snbt):
        if quote:
            if escape: escape=False
            elif ch=='\\': escape=True
            elif ch=='"': quote=False
        elif ch=='"': quote=True
        elif ch=='{': depth+=1
        elif ch=='}': depth-=1
        elif ch==',' and depth==1:
            token=snbt[start+1:i]
            if token.startswith(key+':'):
                value=token[len(key)+1:]
                return json.loads(value) if value.startswith('"') else value
            start=i
    token=snbt[start+1:-1]
    if token.startswith(key+':'):
        value=token[len(key)+1:]
        return json.loads(value) if value.startswith('"') else value
    raise ValueError('Missing root field '+key)

def audit(snapshot):
    records={}
    warnings=[]
    for uid,snbt in snapshot['kingdomNbtSnbt'].items():
        try:
            records[uid]={'name':field(snbt,'name'),'overlordId':field(snbt,'overlordId'),
                          'tributePaid':int(str(field(snbt,'totalTributePaid')).rstrip('Ll'))}
        except (ValueError,TypeError,KeyError) as error:
            warnings.append({'kind':'unreadable_kingdom','uuid':uid,'detail':str(error)})
    for uid,row in records.items():
        master=row['overlordId']
        if not master:continue
        if not UUID.fullmatch(master):
            warnings.append({'kind':'invalid_liege_uuid','subject':uid,'liege':master})
        elif master==uid:
            warnings.append({'kind':'self_vassalage','subject':uid})
        elif master not in records:
            warnings.append({'kind':'missing_liege','subject':uid,'liege':master})
        elif records[master]['overlordId']:
            warnings.append({'kind':'nested_feudal_chain','subject':uid,'liege':master})
    return {'kind':'realmforge-saved-snapshot-feudal-graph-audit-v1',
            'kingdom_count':len(records),
            'subject_count':sum(bool(row['overlordId']) for row in records.values()),
            'subjects':[{'uuid':uid,**row} for uid,row in records.items() if row['overlordId']],
            'warnings':warnings,'warning_count':len(warnings),
            'scope':'Saved kingdom UUID and feudal graph only; does not establish capital ownership, tribute ledger, protect-war or client UI.'}

def main():
    p=argparse.ArgumentParser()
    p.add_argument('snapshot',type=Path)
    p.add_argument('--output',type=Path)
    args=p.parse_args()
    result=audit(json.loads(args.snapshot.read_text(encoding='utf-8')))
    if args.output:args.output.write_text(json.dumps(result,indent=2)+'\n',encoding='utf-8')
    print(json.dumps(result,indent=2))
    raise SystemExit(bool(result['warning_count']))

if __name__=='__main__':main()
