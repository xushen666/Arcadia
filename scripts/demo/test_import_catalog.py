import unittest, tempfile, copy
from pathlib import Path
from import_catalog import read, preflight, recorded_create, import_data, BASE
class FakeApi:
    def __init__(self):self.terms=[];self.games=[];self.promos=[];self.seq=0;self.writes=0
    def new(self,obj):self.seq+=1;self.writes+=1;return {'id':str(self.seq),**obj}
    def page(self,path,**params):
        if path=='/admin/taxonomy':return iter([x for x in self.terms if x['type']==params['type']])
        if path=='/admin/games':return iter(self.games)
        if path=='/admin/promotions':return iter([x for x in self.promos if x['gameId']==params['gameId']])
        raise AssertionError(path)
    def call(self,method,path,**kw):
        data=kw.get('json',{})
        if method=='POST' and path=='/admin/taxonomy':
            x=self.new(data);self.terms.append(x);return x
        if method=='POST' and path=='/admin/games':
            x=self.new({**data,'status':'DRAFT','categories':[],'tags':[],'media':[]});self.games.append(x);return copy.deepcopy(x)
        if method=='POST' and path=='/admin/promotions':
            x=self.new(data);self.promos.append(x);return x
        if path.startswith('/admin/games/'):
            parts=path.split('/');g=next(x for x in self.games if x['id']==parts[3])
            if method=='GET':return copy.deepcopy(g)
            if path.endswith('/terms'):
                self.writes+=1;g['categories']=[{'id':x} for x in data['categoryIds']];g['tags']=[{'id':x} for x in data['tagIds']];return None
            if path.endswith('/media'):
                x=self.new({'mediaType':kw['data']['mediaType'],'sortOrder':int(kw['data']['sortOrder']),
                            'url':f'https://images.invalid/{self.seq+1}.png'});g['media'].append(x);return x
            if path.endswith('/status'):
                self.writes+=1;g['status']=data['status'];return copy.deepcopy(g)
            if method=='PATCH' and len(parts)==4:
                self.writes+=1;g.update(data);return copy.deepcopy(g)
        raise AssertionError((method,path))
class Tests(unittest.TestCase):
    def test_manifest_counts_and_block(self):
        c=read(BASE/'catalog.json');m=read(BASE/'media-manifest.json')
        for slot in m['media']:
            slot['rightsStatus']='PENDING'
        self.assertEqual([],preflight(c,m,BASE))
        with self.assertRaises(ValueError):preflight(c,m,BASE,True)
    def test_pending_intent_blocks_retry(self):
        with tempfile.TemporaryDirectory() as d:
            p=Path(d)/'state.json';state={'created':{},'pending':{}}
            with self.assertRaises(RuntimeError):recorded_create(state,p,'test',lambda: (_ for _ in ()).throw(RuntimeError('simulated interruption')))
            self.assertIn('test',read(p)['pending'])
            with self.assertRaises(RuntimeError):recorded_create(read(p),p,'test',lambda:{'id':'1'})
    def test_catalog_replay_mock(self):
        with tempfile.TemporaryDirectory() as d:
            p=Path(d);img=p/'test.png';img.write_bytes(b'mock bytes');full=read(BASE/'catalog.json');g=full['games'][0];c={'games':[g],'promotions':[full['promotions'][0]]};a=FakeApi();assets=[({'gameKey':g['key'],'mediaType':'COVER','sortOrder':0},img,'image/png','mock-hash')]
            import_data(a,c,assets,p/'state.json');count=a.writes
            self.assertEqual('ON_SALE',a.games[0]['status']);self.assertEqual(1,len(a.games[0]['media']));self.assertEqual(1,len(a.promos))
            import_data(a,c,assets,p/'state.json');self.assertEqual(count,a.writes)
            a.games[0]['media'][0]['url']='https://images.invalid/replacement.png'
            with self.assertRaisesRegex(RuntimeError,'URL'):
                import_data(a,c,assets,p/'state.json')
            self.assertEqual(count,a.writes)

    def test_drafts_only_never_uploads_or_publishes(self):
        with tempfile.TemporaryDirectory() as folder:
            catalog = read(BASE/'catalog.json')
            one = {'games': [catalog['games'][0]], 'promotions': [catalog['promotions'][0]]}
            api = FakeApi()
            path = Path(folder)/'state.json'
            import_data(api, one, [], path, drafts_only=True)
            writes = api.writes
            import_data(api, one, [], path, drafts_only=True)
            self.assertEqual(writes, api.writes)
            self.assertEqual('DRAFT', api.games[0]['status'])
            self.assertTrue(api.games[0]['categories'])
            self.assertEqual([], api.games[0]['media'])
            self.assertEqual([], api.promos)

    def test_notice_updates_only_unchanged_imported_draft(self):
        with tempfile.TemporaryDirectory() as folder:
            catalog = read(BASE/'catalog.json')
            game = copy.deepcopy(catalog['games'][0])
            one = {'games': [game], 'promotions': []}
            api = FakeApi()
            path = Path(folder)/'state.json'
            import_data(api, one, [], path, drafts_only=True)
            original = game['write']['description']
            notice = catalog['mediaNotice']
            one['mediaNotice'] = notice

            api.games[0]['description'] = '人工编辑'
            with self.assertRaisesRegex(RuntimeError, 'description'):
                import_data(api, one, [], path, drafts_only=True)
            self.assertEqual('人工编辑', api.games[0]['description'])

            api.games[0]['description'] = original
            import_data(api, one, [], path, drafts_only=True)
            self.assertEqual(original+'\n\n'+notice, api.games[0]['description'])
            writes = api.writes
            import_data(api, one, [], path, drafts_only=True)
            self.assertEqual(writes, api.writes)
if __name__=='__main__':unittest.main()
