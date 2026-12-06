"""AI 辅助生成（S5.3）：经 Arcadia API 构造准备包中的隔离演示夹具。"""

import argparse
from collections import Counter
from datetime import datetime, timezone
from pathlib import Path
from secrets import token_hex

from import_catalog import Api, BASE, read, recorded_create, save


def lifecycle(admin, fixtures, state, path):
    """生命周期商品使用原创测试封面满足真实上架规则。"""
    from io import BytesIO
    from PIL import Image, ImageDraw

    existing = {row['name']: str(row['id']) for row in admin.page('/admin/games')}
    for game in fixtures['additionalProducts']:
        name, target = game['name'], game['status']
        key = 'lifecycle:' + target
        game_id = state['created'].get(key)
        if game_id:
            if existing.get(name) != game_id:
                raise RuntimeError(f'{key} 与本地状态不匹配')
        else:
            if name in existing:
                raise RuntimeError(f'{key} 属于未记录的同名商品')
            game_id = str(recorded_create(state, path, key, lambda: admin.call('POST', '/admin/games', json={
                'name': name, 'originalPrice': '9.90', 'shortDescription': 'Arcadia 隔离演示生命周期验收商品',
            })))
        resource = '/admin/games/' + game_id
        detail = admin.call('GET', resource)
        if detail['status'] == target:
            continue
        if target == 'DRAFT' or detail['status'] == 'ARCHIVED':
            raise RuntimeError(f'{key} 已出现计划之外的状态')
        if detail['status'] == 'DRAFT':
            media_key = key + ':cover'
            if detail['media']:
                if str(detail['media'][0]['id']) != state['created'].get(media_key):
                    raise RuntimeError(f'{key} 的既有封面未登记')
            else:
                image = Image.new('RGB', (600, 900), '#172554')
                draw = ImageDraw.Draw(image)
                draw.rectangle((80, 160, 520, 730), outline='#93c5fd', width=14)
                draw.text((130, 400), f'ARCADIA DEMO\n{target}', fill='white')
                file = BytesIO()
                image.save(file, format='PNG')
                recorded_create(state, path, media_key, lambda: admin.call(
                    'POST', resource + '/media', data={'mediaType': 'COVER', 'sortOrder': '0'},
                    files={'file': ('lifecycle.png', file.getvalue(), 'image/png')},
                ))
            admin.call('PATCH', resource + '/status', json={'status': 'ON_SALE'})
            detail = admin.call('GET', resource)
        if detail['status'] == 'ON_SALE':
            admin.call('PATCH', resource + '/status', json={'status': 'OFF_SALE'})
        if target == 'ARCHIVED':
            admin.call('DELETE', resource)
        if admin.call('GET', resource)['status'] != target:
            raise RuntimeError(f'{key} 未达到计划状态')


def login_players(base_url, fixtures, credentials, credentials_path):
    players = {}
    for user in fixtures['users']:
        key, name = user['key'], user['username']
        client = Api(base_url)
        players[key] = client
        if key not in credentials:
            credentials[key] = {'password': token_hex(18) + 'Aa#1', 'registered': False}
            save(credentials_path, credentials)
        entry = credentials[key]
        password = entry['password']
        if not entry['registered']:
            try:
                client.call('POST', '/auth/register', json={
                    'username': name, 'email': user['email'],
                    'nickname': user['nickname'], 'password': password,
                })
            except RuntimeError as exc:
                # 未知提交可由登录及档案匹配确认，绝不改动已存在账号的密码。
                if 'HTTP 409 ' not in str(exc):
                    raise
        data = client.call('POST', '/auth/login', json={
            'identifier': name, 'identifierType': 'USERNAME', 'password': password,
        })
        client.s.headers['Authorization'] = 'Bearer ' + data['accessToken']
        profile = client.call('GET', '/me/profile')
        if profile['username'] != name or profile['email'] != user['email'] or data['user']['role'] != 'PLAYER':
            raise RuntimeError(f'{key} 的账号与已声明夹具不匹配')
        if not entry['registered']:
            entry['registered'] = True
            save(credentials_path, credentials)
    return players


def build_orders(players, fixtures, ids, state, path):
    # 先创建 EXPIRE 用例，让其在其余验收执行期间自然到期。
    entries = sorted(fixtures['orders'], key=lambda item: item['action'] != 'EXPIRE')
    counts = Counter()
    for scenario in entries:
        key = scenario['scenarioKey']
        client = players[scenario['userKey']]
        entry = state['orders'].get(key)
        if not entry:
            quote = client.call('POST', '/me/checkout/quote', json={
                'gameIds': [ids[g] for g in scenario['gameKeys']],
            })
            entry = {'request': {'items': [
                {'gameId': line['gameId'], 'confirmedPrice': line['finalPrice']} for line in quote['items']
            ]}}
            state['orders'][key] = entry
            save(path, state)
        if 'orderNo' not in entry:
            order = client.call('POST', '/me/orders', json=entry['request'],
                                headers={'Idempotency-Key': scenario['idempotencyKey']})
            entry['orderNo'] = order['orderNo']
            save(path, state)
        resource = '/me/orders/' + entry['orderNo']
        order = client.call('GET', resource)
        action = scenario['action']
        expected = {'PAY': 'COMPLETED', 'CANCEL': 'CANCELLED'}.get(action)
        if expected and order['status'] == 'PENDING':
            client.call('POST', resource + '/' + action.lower())
            order = client.call('GET', resource)
        valid = (expected,) if expected else ('PENDING', 'CANCELLED')
        if order['status'] not in valid:
            raise RuntimeError(f"{key} 状态为 {order['status']}，与夹具动作 {action} 不符")
        entry['status'] = order['status']
        entry['expiresAt'] = order['expiresAt']
        counts[order['status']] += 1
        save(path, state)
    return counts


def browse_and_collect(base_url, players, fixtures, ids, state, path):
    for scenario in fixtures['wishlistAndCart']:
        client = players[scenario['userKey']]
        for field, endpoint in [('wishlist', '/me/wishlist/items/'), ('cart', '/me/cart/items/')]:
            for key in scenario[field]:
                client.call('PUT', endpoint + ids[key])

    visitor = Api(base_url)
    audiences = [visitor, players['p1'], players['p2']]
    try:
        for key, game_id in ids.items():
            for i in range(state['views'].get(key, 0), 5):
                audiences[i % len(audiences)].call('GET', '/games/' + game_id)
                state['views'][key] = i + 1
                save(path, state)
    finally:
        visitor.s.close()


def check_expiration(players, fixtures, state):
    for scenario in fixtures['orders']:
        if scenario['action'] != 'EXPIRE':
            continue
        key = scenario['scenarioKey']
        client = players[scenario['userKey']]
        endpoint = '/me/orders/' + state['orders'][key]['orderNo']
        result = client.call('GET', endpoint)
        if datetime.fromisoformat(result['expiresAt']) > datetime.now(timezone.utc):
            raise RuntimeError(f"{key} 将在 {result['expiresAt']} 到期")
        if result['status'] not in ('PENDING', 'CANCELLED') or result['payable']:
            raise RuntimeError(f'{key} 过期后仍可支付或状态异常')
        try:
            client.call('POST', endpoint + '/pay')
        except RuntimeError as error:
            if 'ORDER_EXPIRED' not in str(error) and 'ORDER_STATE_CONFLICT' not in str(error):
                raise
        else:
            raise RuntimeError(f'{key} 过期订单的支付意外成功')
        print(f"过期验证：{key} {result['orderNo']} {result['status']} payable=false")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--base-url', default='http://127.0.0.1:8080/api/v1')
    parser.add_argument('--local-dir', type=Path, default=BASE / 'local')
    parser.add_argument('--confirm-demo', required=True, action='store_true',
                        help='确认当前目标是独立演示库，SMTP 已禁用')
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument('--lifecycle-only', action='store_true')
    mode.add_argument('--accounts-only', action='store_true')
    mode.add_argument('--check-expired', action='store_true')
    args = parser.parse_args()
    fixtures = read(BASE / 'business-fixtures.json')
    path = args.local_dir / 'fixture-state.json'
    state = read(path) if path.exists() else {'created': {}, 'pending': {}, 'orders': {}, 'views': {}}
    if state['pending']:
        raise RuntimeError('须先核对生命周期商品的未完成写入')
    if not args.check_expired and not args.accounts_only:
        if not args.lifecycle_only:
            imported = read(args.local_dir / 'import-state.json')
            if imported['pending']:
                raise RuntimeError('商品导入还有未核对写入')
            ids = {g['key']: imported['created']['game:' + g['key']] for g in read(BASE / 'catalog.json')['games']}
        admin = Api(args.base_url)
        admin.login()
        try:
            lifecycle(admin, fixtures, state, path)
        finally:
            admin.s.close()
        if args.lifecycle_only:
            print('三种生命周期商品均已核对。')
            return
    credentials_path = args.local_dir / 'players.json'
    credentials = read(credentials_path) if credentials_path.exists() else {}
    players = login_players(args.base_url, fixtures, credentials, credentials_path)
    try:
        if args.accounts_only:
            print(f'已核对 {len(players)} 个隔离演示玩家。')
        elif args.check_expired:
            check_expiration(players, fixtures, state)
        else:
            counts = build_orders(players, fixtures, ids, state, path)
            browse_and_collect(args.base_url, players, fixtures, ids, state, path)
            print(f"订单状态 {dict(counts)}，玩家 {len(players)}，计划浏览 {sum(state['views'].values())} 次。")
    finally:
        for client in players.values():
            client.s.close()


if __name__ == '__main__':
    main()
