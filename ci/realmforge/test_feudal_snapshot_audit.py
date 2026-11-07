import unittest
from feudal_snapshot_audit import audit,field

A='aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa'
B='bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb'
C='cccccccc-cccc-cccc-cccc-cccccccccccc'
def row(name,liege='',paid=0):
    return '{nested:{name:"misleading",overlordId:"'+C+'"},name:"'+name+'",overlordId:"'+liege+'",totalTributePaid:'+str(paid)+'L}'
class GraphTests(unittest.TestCase):
    def test_root_extractor(self):
        self.assertEqual(field(row('Test'),'overlordId'),'')
        self.assertEqual(field(row('Test'),'name'),'Test')
    def test_valid(self):
        result=audit({'kingdomNbtSnbt':{A:row('A'),B:row('B',A,5)}})
        self.assertEqual(result['warning_count'],0)
        self.assertEqual(result['subject_count'],1)
    def test_missing_liege(self):
        self.assertEqual(audit({'kingdomNbtSnbt':{B:row('B',A)}})['warnings'][0]['kind'],'missing_liege')
    def test_self_liege(self):
        self.assertEqual(audit({'kingdomNbtSnbt':{A:row('A',A)}})['warnings'][0]['kind'],'self_vassalage')
    def test_nested_liege(self):
        kinds=[e['kind'] for e in audit({'kingdomNbtSnbt':{A:row('A',B),B:row('B',C),C:row('C')}})['warnings']]
        self.assertIn('nested_feudal_chain',kinds)
if __name__=='__main__':unittest.main()
