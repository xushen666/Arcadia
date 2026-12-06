"""S5.3 catalog importer; network writes target local Arcadia only.
Requires requests and Pillow for apply. Admin credentials come from input or process variables.
"""
import argparse, getpass, hashlib, json, os, sys
from datetime import datetime, timedelta, timezone
from decimal import Decimal
from pathlib import Path
from urllib.parse import urlparse

BASE=Path(__file__).resolve().parent

def read(p):
    return json.loads(Path(p).read_text(encoding='utf-8'))

def save(p,obj):
    p=Path(p); p.parent.mkdir(parents=True,exist_ok=True)
    tmp=p.with_suffix(p.suffix+'.tmp'); tmp.write_text(json.dumps(obj,ensure_ascii=False,indent=2)+'\n',encoding='utf-8'); tmp.replace(p)

# AI 辅助修订（S5.3）：复用商品说明字段展示演示素材来源。
def game_payload(game, media_notice):
    payload = game['write'].copy()
    if media_notice:
        payload['description'] = '\n\n'.join(filter(None, (payload['description'], media_notice)))
    return payload

def preflight(catalog,manifest,root,require_assets=False):
    games=catalog['games']; slots=manifest['media']; keys={g['key'] for g in games}
    assert len(games)==len(keys)==20
    assert len({g['write']['name'] for g in games})==20
    assert sorted(g['write']['featuredSort'] for g in games if g['write']['featuredSort'] is not None)==list(range(1,7))
    assert sum(Decimal(g['write']['originalPrice'])==0 for g in games)==2
    expected={(g['key'],t,o) for g in games for t,o in [('COVER',0),('HERO',0)]+[('SCREENSHOT',i) for i in range(4)]}
    assert len(slots)==len(expected)==120
    assert {(s['gameKey'],s['mediaType'],s['sortOrder']) for s in slots}==expected
    prices={g['key']:Decimal(g['write']['originalPrice']) for g in games}
    assert len(catalog['promotions'])==8 and len({p['gameKey'] for p in catalog['promotions']})==8
    for p in catalog['promotions']:
        assert 0<=Decimal(p['salePrice'])<=prices[p['gameKey']]
        assert p['startOffsetHours']<p['endOffsetHours']
    for g in games:
        w=game_payload(g, catalog.get('mediaNotice')); assert 0<len(w['name'])<=200 and 0<len(w['shortDescription'])<=500
        assert len(w['description'])<=20000 and len(w['description'].encode())<=60000
        assert len(w['developer'])<=150 and len(w['publisher'])<=150
        datetime.strptime(w['releaseDate'],'%Y-%m-%d')
        assert len(g['categories'])<=20 and len(g['tags'])<=20
    approved=[]; missing=[]; hashes=set()
    for s in slots:
        slot=(s['gameKey'],s['mediaType'],s['sortOrder'])
        if s['rightsStatus']!='APPROVED' or not s.get('rightsEvidence') or not s.get('localPath') or not s.get('sourceUrl'):
            missing.append(slot);continue
        path=(root/s['localPath']).resolve()
        if not path.is_relative_to(root.resolve()): raise ValueError(f'素材路径越界：{slot}')
        if not path.is_file(): raise ValueError(f'素材文件缺失：{slot}')
        if not 0<path.stat().st_size<=10*1024*1024: raise ValueError(f'素材大小不合规：{slot}')
        from PIL import Image
        with Image.open(path) as im:
            fmt=im.format; w,h=im.size
            if fmt not in ('JPEG','PNG','WEBP') or not (0<w<=8192 and 0<h<=8192 and w*h<=32_000_000): raise ValueError(f'格式/尺寸不合规：{slot}')
            im.verify()
        with Image.open(path) as im: im.load()
        sha=hashlib.sha256(path.read_bytes()).hexdigest()
        if s.get('sha256')!=sha: raise ValueError(f'素材哈希缺失或变更：{slot}')
        if (s.get('width'),s.get('height'),s.get('format'))!=(w,h,fmt):
            raise ValueError(f'素材清单尺寸或格式与实际文件不符：{slot}')
        if (s['gameKey'],sha) in hashes: raise ValueError(f'同游戏素材重复：{slot}')
        hashes.add((s['gameKey'],sha)); approved.append((s,path,{'JPEG':'image/jpeg','PNG':'image/png','WEBP':'image/webp'}[fmt],sha))
    prototypes = sum(s['sourceKind']=='prototype-candidate'
                     or s.get('priorCandidate',{}).get('sourceKind')=='prototype-candidate' for s in slots)
    print(f'商品={len(games)} 素材槽位={len(slots)} 已检查原型候选={prototypes} 已通过许可与解码={len(approved)} 未就绪={len(missing)}')
    if require_assets and missing: raise ValueError('存在未确认许可或未下载的素材，禁止执行导入。')
    return approved

class Api:
    def __init__(self,base):
        import requests
        u=urlparse(base)
        if u.scheme!='http' or u.hostname not in ('localhost','127.0.0.1','::1') or u.username or u.password or u.query or u.fragment or u.path.rstrip('/')!='/api/v1': raise ValueError('仅允许本地 http://127.0.0.1:8080/api/v1 类地址')
        self.base=base.rstrip('/'); self.s=requests.Session(); self.s.trust_env=False
    def call(self,method,path,**kwargs):
        r=self.s.request(method,self.base+path,timeout=(5,60),allow_redirects=False,**kwargs)
        try: obj=r.json()
        except ValueError: raise RuntimeError(f'{method} {path}: HTTP {r.status_code} 非 JSON 响应') from None
        if not r.ok or obj.get('code')!='SUCCESS': raise RuntimeError(f'{method} {path}: HTTP {r.status_code} 业务码={obj.get("code","UNKNOWN")}')
        return obj['data']
    def page(self,path,**params):
        p=1
        while True:
            result=self.call('GET',path,params={**params,'page':p,'pageSize':100})
            yield from result['items']
            if p>=result['totalPages']:break
            p+=1
    def login(self):
        name=os.environ.get('ARCADIA_DEMO_ADMIN_USERNAME') or input('本地管理员用户名: ').strip()
        pw=os.environ.get('ARCADIA_DEMO_ADMIN_PASSWORD') or getpass.getpass('管理员密码: ')
        data=self.call('POST','/auth/login',json={'identifier':name,'identifierType':'USERNAME','password':pw})
        if data['user']['role']!='ADMIN': raise RuntimeError('必须使用管理员账号')
        self.s.headers['Authorization']='Bearer '+data['accessToken']

# AI 辅助修订（S5.3）：将对象 URL 与媒体 ID 放在同一条成功记录中。
def remember_media(state, mark, image):
    url = image['url']
    if not url:
        raise RuntimeError(f'{mark} 未返回图片 URL')
    state['mediaUrls'][mark] = url

# A persistent intent is saved before each non-idempotent write. An interrupted request must be reconciled manually.
def recorded_create(state,p,key,fn,remember=None):
    if key in state['pending']: raise RuntimeError(f'存在未核对的写入意图 {key}，请查实际 API 状态后修订本地 state；不要盲目重跑')
    state['pending'][key]=True; save(p,state)
    result=fn()
    state['created'][key]=str(result['id'])
    if remember:
        remember(result)
    state['pending'].pop(key)
    save(p,state)
    return result['id']

def import_data(api,catalog,assets,state_path,drafts_only=False):
    state=read(state_path) if state_path.exists() else {'created':{},'pending':{},'mediaHashes':{}}
    if state['pending']: raise RuntimeError('存在未核对的写入意图；先核对实际数据库/API，禁止自动重复写入。')
    state.setdefault('mediaUrls',{})
    save(state_path,state)
    terms={}
    for typ,field in [('CATEGORY','categories'),('TAG','tags')]:
        existing={x['name']:x['id'] for x in api.page('/admin/taxonomy',type=typ)}
        names=sorted({n for g in catalog['games'] for n in g[field]})
        for n in names:
            if n not in existing:
                existing[n]=recorded_create(state,state_path,f'term:{typ}:{n}',lambda n=n,typ=typ:api.call('POST','/admin/taxonomy',json={'name':n,'type':typ,'sortOrder':0}))
            terms[typ,n]=str(existing[n])
    all_games={}
    for row in api.page('/admin/games'):
        all_games.setdefault(row['name'],[]).append(str(row['id']))
    ids={}
    for g in catalog['games']:
        payload = game_payload(g, catalog.get('mediaNotice'))
        key=g['key']; marker='game:'+key; name=payload['name']; known=state['created'].get(marker)
        if known:
            if all_games.get(name)!=[known]: raise RuntimeError(f'{key} 已记录 ID 与现有商品不符，停止')
            gid=known
        else:
            if name in all_games: raise RuntimeError(f'{key} 同名商品已存在，先核对后将明确归属的 ID 写入本地 state；禁止自动覆盖')
            gid=str(recorded_create(state,state_path,marker,lambda:api.call('POST','/admin/games',json=payload)))
        ids[key]=gid
        resource = f'/admin/games/{gid}'
        detail=api.call('GET',resource)
        if detail['status'] not in ('DRAFT','ON_SALE'): raise RuntimeError(f'{key} 状态不允许自动导入')
        changes = {field for field, value in payload.items() if detail.get(field) != value}
        # 只给此前按清单导入的草稿补充来源声明，保留手动编辑。
        if (known and detail['status'] == 'DRAFT' and catalog.get('mediaNotice') and changes == {'description'}
                and detail.get('description') == g['write']['description']):
            detail = api.call('PATCH', resource, json={'description': payload['description']})
            changes = {field for field, value in payload.items() if detail.get(field) != value}
        if changes: raise RuntimeError(f'{key} 现有商品与清单不同，请人工核对字段 {sorted(changes)}')
        expected_c=sorted(terms['CATEGORY',n] for n in g['categories']);expected_t=sorted(terms['TAG',n] for n in g['tags'])
        actual_c=sorted(str(x['id']) for x in detail['categories']);actual_t=sorted(str(x['id']) for x in detail['tags'])
        if (actual_c,actual_t)!=(expected_c,expected_t):
            if actual_c or actual_t: raise RuntimeError(f'{key} 分类已有其他内容，请核对')
            api.call('PUT',f'/admin/games/{gid}/terms',json={'categoryIds':expected_c,'tagIds':expected_t})
        if drafts_only:
            print(f'商品资料与分类已核对：{key} (ID {gid}, {detail["status"]})')
            continue
        by_slot={(m['mediaType'],m['sortOrder']):m for m in detail['media']}
        for s,path,mime,sha in assets:
            if s['gameKey']!=key:continue
            slot=(s['mediaType'],s['sortOrder']); mark=f'media:{key}:{slot[0]}:{slot[1]}'
            if slot in by_slot:
                actual = by_slot[slot]
                if (state['created'].get(mark)!=str(actual['id']) or state['mediaHashes'].get(mark)!=sha
                    or not actual['url'] or state['mediaUrls'].get(mark)!=actual['url']):
                    raise RuntimeError(f'{mark} 现有媒体 ID、文件哈希或 URL 与导入状态不符，停止以避免覆盖')
                continue
            if mark in state['created']: raise RuntimeError(f'{mark} 已登记但服务器缺失，请核对')
            def upload():
                with path.open('rb') as f:
                    return api.call('POST',f'/admin/games/{gid}/media',data={'mediaType':slot[0],'sortOrder':str(slot[1])},files={'file':(path.name,f,mime)})
            # record hash before request; pending intent blocks ambiguous retries
            state['mediaHashes'][mark]=sha;save(state_path,state)
            recorded_create(state,state_path,mark,upload,
                            remember=lambda image: remember_media(state,mark,image))
        if detail['status']=='DRAFT':api.call('PATCH',f'/admin/games/{gid}/status',json={'status':'ON_SALE'})
        print(f'商品已核对并上架：{key} (ID {gid})')
    if drafts_only:
        print('草稿资料核对完成；媒体、上架及促销等待完整导入。')
        return
    if not any(key.startswith('promotion:') for key in state['created']):
        state['promotionAnchor']=datetime.now(timezone.utc).isoformat()
        save(state_path,state)
    anchor=datetime.fromisoformat(state['promotionAnchor'])
    for p in catalog['promotions']:
        gid=ids[p['gameKey']];mark='promotion:'+p['gameKey'];existing=list(api.page('/admin/promotions',gameId=gid))
        def ts(h):return (anchor+timedelta(hours=h)).isoformat().replace('+00:00','Z')
        body={'gameId':gid,'name':p['name'],'salePrice':p['salePrice'],'startAt':ts(p['startOffsetHours']),'endAt':ts(p['endOffsetHours']),'enabled':True}
        if mark in state['created']:
            matches=[x for x in existing if str(x['id'])==state['created'][mark]]
            if len(matches)!=1 or matches[0]['salePrice']!=body['salePrice'] or matches[0]['name']!=body['name'] or not matches[0]['enabled'] or any(datetime.fromisoformat(matches[0][k].replace('Z','+00:00'))!=datetime.fromisoformat(body[k].replace('Z','+00:00')) for k in ('startAt','endAt')):raise RuntimeError(f'{mark} 已登记促销不符，请核对')
            continue
        if existing:raise RuntimeError(f'{mark} 已有促销，先核对时间区间，禁止盲目新增')
        if anchor+timedelta(hours=p['endOffsetHours'])<=datetime.now(timezone.utc):raise RuntimeError(f'{mark} 原计划已过期，人工确认后再安排')
        recorded_create(state,state_path,mark,lambda:api.call('POST','/admin/promotions',json=body))
    print('导入调用完成；仍须实际浏览器和数据库验收，不代表 S5.3 通过。')

def main():
    parser=argparse.ArgumentParser();parser.add_argument('--repo-root',type=Path,required=True);parser.add_argument('--catalog',type=Path,default=BASE/'catalog.json');parser.add_argument('--manifest',type=Path,default=BASE/'media-manifest.json');parser.add_argument('--base-url',default='http://127.0.0.1:8080/api/v1');parser.add_argument('--state',type=Path,default=BASE/'local/import-state.json');parser.add_argument('--apply',action='store_true')
    parser.add_argument('--confirm-demo',action='store_true',help='确认目标是独立演示环境，SMTP 已禁用')
    parser.add_argument('--drafts-only',action='store_true',help='仅录入草稿资料和分类，等待素材许可')
    args=parser.parse_args()
    cat=read(args.catalog);manifest=read(args.manifest)
    assets=preflight(cat,manifest,args.repo_root,args.apply and not args.drafts_only)
    if not args.apply:print('仅离线检查；没有访问 API、数据库或 OSS。');return
    if not args.confirm_demo and input('确认仅连接独立演示库且 SMTP 已禁用？输入 APPLY: ')!='APPLY':
        raise RuntimeError('未确认，已停止')
    api=Api(args.base_url);api.login()
    try: import_data(api,cat,assets,args.state,args.drafts_only)
    finally:
        try:api.call('POST','/auth/logout')
        except Exception:pass
        api.s.close()
if __name__=='__main__':
    try:main()
    except Exception as exc:
        print(f'已停止：{type(exc).__name__}: {exc}',file=sys.stderr);sys.exit(1)
