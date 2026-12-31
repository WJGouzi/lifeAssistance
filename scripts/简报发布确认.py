"""监看 Mac 已部署的简报。核对当次调度和线上归档后原子更新手机读取的标记。"""
import argparse
import datetime as dt
import json
import os
from pathlib import Path
import plistlib
import re
import shutil
import subprocess
import sys
import time

HOME = Path.home()
SITE = HOME / 'Library/Application Support/briefing-site'
STATE = HOME / '.gemini/antigravity/sidecar_data/daily-briefing-refresh/data/trigger-state.json'
SUPPORT = HOME / 'Library/Application Support/生活助手/简报通知'
ZONE = dt.timezone(dt.timedelta(hours=8))
BASE = 'https://briefing.wjlhm.top/'
MARKER = 'briefing-ready.json'
MAX_AGE = 45 * 60 * 1000


def millis():
    return time.time_ns() // 1000000


def fetch(url):
    return subprocess.check_output(['/usr/bin/curl', '--fail', '--silent', '--show-error',
                                    '--max-time', '12', '--proto', '=https', url])


def candidate(site, date, edition, start):
    # 生成器最后写入版次文件。归档必须与本次构建的内嵌内容和当前网页脚本对应。
    page = site / (edition + '.html')
    if not page.exists():
        return
    assembled = page.stat().st_mtime_ns // 1000000
    if not start <= assembled <= start + MAX_AGE:
        return
    html = page.read_bytes()
    script = re.search(rb'src="(web-assets/briefing\.[a-f0-9]+\.js)"', html)
    if not script or not html.strip().endswith(b'</html>'):
        return
    body = (site / script[1].decode()).read_bytes()
    key = re.search(rb'var ISSUE_KEY = "([0-9-]+)#([0-9]+)#(morning|evening)";', body)
    if not key or key[1].decode() != date or key[3].decode() != edition:
        return
    for snapshot in sorted((site / 'archive').glob(date + '_????.html'), reverse=True):
        if not re.fullmatch(r'\d{4}-\d\d-\d\d_[0-2]\d[0-5]\d\.html', snapshot.name):
            continue
        content = snapshot.read_bytes()
        if key[0] not in content or not content.strip().endswith(b'</html>'):
            continue
        return dict(date=date, issue=int(key[2]), file=snapshot.name,
                    scheduledAt=start, assembledAt=assembled), content


def publish(site, state, base=BASE, read=fetch):
    target = site / MARKER
    old = json.loads(target.read_text()) if target.exists() else {}
    result = dict(old)
    runs = json.loads(state.read_text())['runs']
    now = millis()
    for slot, run in sorted(runs.items()):
        edition = run.get('edition')
        if edition not in ('morning', 'evening') or run.get('status') not in ('triggered', 'skipped'):
            continue
        date = slot.split('@')[0]
        start = int(dt.datetime.fromisoformat(slot.replace('@', 'T')).replace(tzinfo=ZONE).timestamp() * 1000)
        if not 0 <= now - start <= MAX_AGE:
            continue
        if run['status'] == 'skipped':
            result[edition] = dict(date=date, scheduledAt=start, skipped=True)
            continue
        if result.get(edition, {}).get('scheduledAt') == start and result[edition].get('publishedAt'):
            continue
        launched = int(dt.datetime.fromisoformat(run['at']).timestamp() * 1000)
        match = candidate(site, date, edition, max(start, launched))
        if not match:
            continue
        item, content = match
        # 避免反向代理缓存或部署尚未完成导致旧期误报。
        if read(base + 'archive/' + item['file'] + '?verify=' + str(now)) != content:
            continue
        item.update(scheduledAt=start, publishedAt=millis())
        result[edition] = item
        print(edition, item, flush=True)
    if result != old or not target.exists():
        tmp = target.with_suffix('.json.tmp')
        tmp.write_text(json.dumps(result, separators=(',', ':')) + '\n')
        os.replace(tmp, target)


def install(probe):
    # 独立安装到用户目录，后续清理 Git 工作区不影响已安装的任务。
    SUPPORT.mkdir(parents=True, exist_ok=True)
    script = SUPPORT / Path(__file__).name
    shutil.copyfile(__file__, script)
    label = 'com.wangjun.lifetools.briefing-ready' + ('.probe' if probe else '')
    site = SITE / probe
    state = SUPPORT / (probe + '.json') if probe else STATE
    args = [sys.executable, str(script)] + (['--probe', probe] if probe else [])
    config = dict(Label=label, ProgramArguments=args, RunAtLoad=True, StartInterval=60,
                  WatchPaths=[str(site / name) for name in ('morning.html', 'evening.html', 'web.html')] +
                             [str(state), str(site)], ThrottleInterval=2,
                  StandardOutPath=str(SUPPORT / (label + '.log')),
                  StandardErrorPath=str(SUPPORT / (label + '.err')))
    plist = HOME / 'Library/LaunchAgents' / (label + '.plist')
    domain = 'gui/' + str(os.getuid())
    if plist.exists():
        subprocess.run(['launchctl', 'bootout', domain + '/' + label], check=False)
    plist.write_bytes(plistlib.dumps(config))
    subprocess.run(['launchctl', 'bootstrap', domain, str(plist)], check=True)


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--install', action='store_true')
    parser.add_argument('--probe', default='')
    args = parser.parse_args()
    if args.probe and not re.fullmatch(r'test-[0-9a-f]{32}', args.probe):
        parser.error('无效的隔离测试目录')
    if args.install:
        install(args.probe)
    elif args.probe:
        publish(SITE / args.probe, SUPPORT / (args.probe + '.json'), BASE + args.probe + '/')
    else:
        publish(SITE, STATE)
