#!/usr/bin/env python3
"""把新版本 APK 发布到 Cloudflare R2 公开桶（知乐记账稳定下载线路）。

用法：python r2_publish.py <apk文件> <版本名> <versionCode> <更新说明>
桶里只保留最近 5 个版本的 APK（zhile-<版本名>-b<code>.apk），外加 zhile-latest.apk、
latest.json、index.html；更早的版本会被删除。

Token 来源：环境变量 CF_API_TOKEN，或 D:\\重要文件\\Cloudflare.txt 里的研题库令牌
（可用 CF_TXT 指定其它路径）。
"""
import io, os, re, sys, json, urllib.request, urllib.error

ACC = '8f28e1618a6b02ad1ccf09f5e80f5b3d'
BUCKET = 'zhile-apk'
KEEP = 5


def token():
    t = os.environ.get('CF_API_TOKEN', '').strip()
    if t:
        return t
    p = os.environ.get('CF_TXT', r'D:/重要文件/Cloudflare.txt')
    txt = io.open(p, encoding='utf-8', errors='ignore').read()
    m = re.search(r'账号（研题库）[^\n]*\n[^\n]*令牌：(cfat_\w+)', txt)
    if not m:
        raise SystemExit('找不到 Cloudflare 令牌')
    return m.group(1)


TK = token()


def api(method, path, data=None, headers=None):
    h = {'Authorization': 'Bearer ' + TK}
    h.update(headers or {})
    req = urllib.request.Request('https://api.cloudflare.com/client/v4' + path, data=data, method=method, headers=h)
    try:
        with urllib.request.urlopen(req, timeout=600) as r:
            return r.status, r.read()
    except urllib.error.HTTPError as e:
        return e.code, e.read()


def put(key, data, ctype):
    st, body = api('PUT', f'/accounts/{ACC}/r2/buckets/{BUCKET}/objects/{key}', data, {'Content-Type': ctype})
    print(key, st, len(data), '' if st == 200 else body[:200].decode('utf-8', 'replace'))
    if st != 200:
        raise SystemExit('上传失败：' + key)


def main():
    if len(sys.argv) < 5:
        raise SystemExit('用法：python r2_publish.py <apk> <版本名> <versionCode> <更新说明>')
    apk, vn, vc, notes = sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4]
    vc = int(vc)
    data = io.open(apk, 'rb').read()
    fn = f'zhile-{vn}-b{vc}.apk'
    put(fn, data, 'application/vnd.android.package-archive')
    put('zhile-latest.apk', data, 'application/vnd.android.package-archive')

    latest = {'versionCode': vc, 'versionName': vn, 'apk': 'zhile-latest.apk',
              'notes': notes, 'sizeMb': round(len(data) / 1048576.0, 2)}
    put('latest.json', json.dumps(latest, ensure_ascii=False).encode('utf-8'), 'application/json')

    # 列出现有对象：保留最新 5 个版本，删除更早的
    st, body = api('GET', f'/accounts/{ACC}/r2/buckets/{BUCKET}/objects')
    keys = [o['key'] for o in json.loads(body).get('result', [])]
    vers = []
    for k in keys:
        m = re.match(r'^zhile-(\d+(?:\.\d+)*)-b(\d+)\.apk$', k)
        if m:
            vers.append((int(m.group(2)), k))
    vers.sort(reverse=True)
    drop = [k for _, k in vers[KEEP:]]
    for k in drop:
        st, _ = api('DELETE', f'/accounts/{ACC}/r2/buckets/{BUCKET}/objects/{k}')
        print('删除旧版本', k, st)

    # 重新生成下载页
    rows = []
    meta = {k: '' for _, k in vers[:KEEP]}
    st, body = api('GET', f'/accounts/{ACC}/r2/buckets/{BUCKET}/objects')
    keep_objs = sorted([o['key'] for o in json.loads(body).get('result', []) if o['key'] != 'zhile-latest.apk'])
    for k in [k for _, k in vers[:KEEP]]:
        rows.append(f'<li><a href="{k}"><b>{k[:-4]}</b>（{round(len(data)/1048576.0,1)} MB）</a></li>')
    html = ('<!DOCTYPE html><html lang="zh-CN"><head><meta charset="utf-8">'
            '<meta name="viewport" content="width=device-width,initial-scale=1"><title>知乐记账 · 下载</title>'
            '<style>body{font-family:-apple-system,"PingFang SC","Microsoft YaHei",sans-serif;background:#f5f6f8;margin:0;padding:24px 16px}'
            'main{max-width:560px;margin:0 auto;background:#fff;border-radius:16px;padding:22px 20px}'
            'a{color:#2563eb;text-decoration:none}.big{display:block;text-align:center;background:#2563eb;color:#fff;border-radius:12px;padding:14px;font-size:16px;font-weight:600;margin:12px 0 18px}'
            'li{padding:10px 0;border-bottom:1px solid #eee;font-size:14px;list-style:none}ul{padding:0}</style></head><body><main>'
            f'<h1>知乐记账 · 安装包下载</h1><p>最新版本 {vn}（b{vc}），保留最近 {KEEP} 个版本。</p>'
            f'<a class="big" href="zhile-latest.apk">下载最新版 {vn}（{latest["sizeMb"]} MB）</a>'
            f'<ul>{"".join(rows)}</ul></main></body></html>')
    put('index.html', html.encode('utf-8'), 'text/html; charset=utf-8')
    print('已发布：https://pub-a7ef12e48fc64ccca82b4da2ef957456.r2.dev/index.html')


if __name__ == '__main__':
    main()
