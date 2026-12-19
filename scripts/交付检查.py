#!/usr/bin/env python3
"""生活助手交付检查。只读盘点 Git，打包时在同一提交前后重复检查。"""
import argparse
import hashlib
import os
from pathlib import Path
import re
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
GRADLE = "app/build.gradle.kts"
PACKAGE = "com.wj.personalAssistance"
CERT = "ed419e13ff75286abb87d9e42940c7b9751f74e9048dc5c35f9e3fe79824e9cd"
PRIVATE = Path.home() / ".android/lifetools"
REVIEW = "LIFETOOLS_REVIEW_SNAPSHOT"


def require(condition, message):
    if not condition:
        raise ValueError(message)


def git(*args, cwd=None):
    return subprocess.check_output(["git", "-c", "core.quotepath=false", *args],
                                   cwd=cwd or ROOT).decode().rstrip("\n")


def commit(ref):
    return git("rev-parse", "--verify", "--end-of-options", ref + "^{commit}")


def included(rev, target="develop"):
    result = subprocess.run(["git", "merge-base", "--is-ancestor", rev, target], cwd=ROOT)
    if result.returncode not in (0, 1):
        result.check_returncode()
    return result.returncode == 0


def version(source):
    name = re.search(r'^\s*versionName\s*=\s*"([^"]+)"', source, re.M)
    code = re.search(r'^\s*versionCode\s*=\s*(\d+)', source, re.M)
    require(name and code, "无法解析 Android 版本")
    return name[1], int(code[1])


def baseline():
    branch = git("branch", "--show-current")
    current = version((ROOT / GRADLE).read_text())
    dev = version(git("show", "develop:" + GRADLE))
    stable = version(git("show", "main:" + GRADLE))
    print(f"当前 {branch or '分离 HEAD'} {commit('HEAD')[:12]} {current}，develop {dev}，main {stable}")
    require(branch and branch != "main", "请从最新 develop 切出任务分支")
    require(included("develop", "HEAD") and current == dev, "当前分支基线或版本落后，禁止继续开发或构建")
    require(commit("refs/tags/v" + stable[0]) == commit("main") and included("main"),
            "main、稳定版标签与 develop 的关系异常")
    require(dev[1] > stable[1] and dev[0] != stable[0], "develop 尚未推进到下一开发版本")
    for ref in git("for-each-ref", "--format=%(refname)", "refs/remotes").splitlines():
        if ref.endswith("/develop"):
            require(included(ref), f"请先同步 {ref} 的新提交")
    return branch, dev


def dirty_id(path, status):
    # 绑定路径、索引、已跟踪差异和未跟踪文件内容。忽略项不会进入状态或输出。
    digest = hashlib.sha256(os.fsencode(path) + status.encode())
    for extra in [[], ["--cached"]]:
        digest.update(subprocess.check_output(
            ["git", "diff", "--no-ext-diff", "--binary", *extra], cwd=path))
    for entry in status.split("\0"):
        if entry.startswith("?? "):
            file = path / entry[3:]
            if file.is_symlink():
                digest.update(os.fsencode(os.readlink(file)))
            else:
                digest.update(git("hash-object", "--no-filters", "--", entry[3:], cwd=path).encode())
    return digest.hexdigest()[:16]


def inventory():
    pending = {}
    refs = git("for-each-ref", "--format=%(objectname) %(refname)", "refs/heads", "refs/remotes")
    candidates = {}
    for line in refs.splitlines():
        oid, ref = line.split(" ", 1)
        candidates.setdefault(oid, []).append(ref)
    for item in git("worktree", "list", "--porcelain", "-z").strip("\0").split("\0\0"):
        fields = dict(row.split(" ", 1) for row in item.split("\0") if " " in row)
        path = Path(fields["worktree"])
        if "HEAD" not in fields:
            continue  # 裸仓库
        require(path.is_dir() and Path(git("rev-parse", "--show-toplevel", cwd=path)).samefile(path),
                f"工作区不可读，请核对 {path}")
        oid = fields["HEAD"]
        print(f"工作区 {path} {fields.get('branch', '分离 HEAD')} {oid[:12]}")
        candidates.setdefault(oid, []).append(str(path))
        private = [x for x in ("secrets.properties", "signing.properties") if (path / x).is_file()]
        print("  本地私有配置文件", "、".join(private) or "无，需检查共享配置")
        status = git("status", "--porcelain=v1", "--no-renames", "-z", "-uall", cwd=path)
        if status:
            print(status.replace("\0", "\n").rstrip())
            pending[dirty_id(path, status)] = f"未提交改动 {path}"
    for oid, sources in candidates.items():
        if not included(oid):
            key = oid[:16]
            pending[key] = "待核对提交 " + "、".join(sources)
            print(git("log", "--oneline", "--right-only", "--cherry-mark", "develop..." + oid))
    for row in git("stash", "list", "--format=%H %gd %s").splitlines():
        oid, description = row.split(" ", 1)
        tracked = git("diff", "--name-only", "-z", oid + "^1", oid).count("\0")
        parents = git("show", "-s", "--format=%P", oid).split()
        untracked = git("ls-tree", "-r", "-z", parents[2]).count("\0") if len(parents) > 2 else 0
        pending[oid[:16]] = f"{description}（跟踪差异 {tracked}，额外文件 {untracked}）"
    for key, detail in pending.items():
        print(f"需核对 {key}  {detail}")
    return pending


def verify_scope(required, reviews, gradle=False):
    branch, dev = baseline()
    require(branch == "develop", "正式打包只允许在 develop 集成工作区进行")
    require(not git("status", "--porcelain", "-uall"), "集成工作区有未提交改动")
    require(not git("ls-files", "--", "secrets.properties", "signing.properties", "local.properties",
                    "*.jks", "*.keystore", "nas_config.json"), "私有配置或签名文件进入了版本控制")
    for state in ("MERGE_HEAD", "CHERRY_PICK_HEAD", "rebase-merge", "rebase-apply", "REVERT_HEAD"):
        require(not (ROOT / git("rev-parse", "--git-path", state)).exists(), f"Git 操作尚未结束 {state}")
    head = commit("HEAD")
    for rev in required:
        oid = commit(rev)
        require(included(oid, head), f"构建提交缺少 {rev}")
        print(f"已包含 {oid[:12]}")
    pending = inventory()
    snapshot = hashlib.sha256((head + repr(sorted(pending))).encode()).hexdigest()
    if gradle:
        require(os.environ.get(REVIEW) == snapshot, "请先运行 python3 scripts/交付检查.py 打包，确认归集范围")
    else:
        for review in reviews:
            key, _, reason = review.partition("=")
            require(key in pending and reason.strip(), f"核对编号失效或缺少原因 {key}")
            print(f"已核对 {key}  {reason}")
            del pending[key]
        require(not pending, "仍有未核对项目，请先查明每项是否已纳入、等价、在做或明确延期")
    return head, dev, snapshot


def signing():
    path = os.environ.get("LIFETOOLS_SIGNING_PROPERTIES")
    if not path:
        path = ROOT / "signing.properties"
        if not path.is_file():
            path = PRIVATE / "signing.properties"
    require((ROOT / path).is_file(), "缺少正式签名配置，停止 Release 打包")
    os.environ["LIFETOOLS_SIGNING_PROPERTIES"] = str(ROOT / path)


def verify_apk(variant, dev):
    sdk = Path(os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
               or Path.home() / "Library/Android/sdk")
    tools = sdk / "build-tools/35.0.0"
    apk = ROOT / f"app/build/outputs/apk/{variant}/app-{variant}.apk"
    debug = variant == "debug"
    expected = PACKAGE + (".debug" if debug else "")
    name = dev[0] + ("-debug" if debug else "")
    manifest = subprocess.check_output([tools / "aapt", "dump", "badging", apk], text=True)
    require(f"package: name='{expected}' versionCode='{dev[1]}' versionName='{name}'" in manifest
            and ("application-debuggable" in manifest) == debug, f"{variant} 包名、版本或调试标志错误")
    sig = subprocess.check_output([tools / "apksigner", "verify", "--print-certs", apk], text=True)
    if not debug:
        require(re.findall(r"Signer #\d+ certificate SHA-256 digest: (\w+)", sig) == [CERT],
                "正式签名证书不匹配")
    # 只比对内存中的配置，禁止打印反编译输出和令牌。
    analyzer = sdk / "cmdline-tools/latest/bin/apkanalyzer"
    cls = "com.lifeassistance.feature.knowledgebase.BuildConfig"
    dex = subprocess.check_output([analyzer, "dex", "code", "--class", cls, apk], text=True)
    source = ROOT / "feature/feature-knowledge-base/build/generated/source/buildConfig" / variant
    config = (source / (cls.replace(".", "/") + ".java")).read_text()
    token = re.search(r'KB_MOBILE_TOKEN\s*=\s*"([A-Za-z0-9._~+/=-]{20,256})"', config)
    require(token and re.search(r'KB_MOBILE_TOKEN:[^\n]*= "' + re.escape(token[1]) + '"', dex),
            f"{variant} APK 内知序令牌缺失或与构建配置不一致")
    print(f"通过 {expected} {name} ({dev[1]}) 签名、调试标志与知序配置  {apk}")


def main():
    sys.stdout.reconfigure(line_buffering=True)
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action", choices=["基线", "盘点", "打包", "构建前检查"])
    parser.add_argument("--包含", action="append", default=[], metavar="归集提交")
    parser.add_argument("--已核对", action="append", default=[], metavar="编号=原因")
    args = parser.parse_args()
    if args.action == "基线":
        baseline()
        print(git("status", "--short", "--branch", "-uall"))
    elif args.action == "盘点":
        inventory()
    elif args.action == "构建前检查":
        verify_scope([], [], gradle=True)
    else:
        require(args.包含, "请用 --包含 指明本次应纳入的提交，可重复填写")
        before = verify_scope(args.包含, args.已核对)
        signing()
        java = Path(os.environ.get("JAVA_HOME", "")) / "bin/java"
        require(java.is_file() and 'version "17.' in subprocess.check_output(
            [java, "-version"], stderr=subprocess.STDOUT, text=True), "请将 JAVA_HOME 指向 JDK 17")
        env = {**os.environ, REVIEW: before[2]}
        subprocess.run(["./gradlew", "testDebugUnitTest", ":app:assembleDebug", ":app:assembleRelease",
                        "--rerun-tasks"], cwd=ROOT, env=env, check=True)
        for variant in ("debug", "release"):
            verify_apk(variant, before[1])
        require(verify_scope(args.包含, args.已核对) == before, "构建期间提交或归集范围变化，需重新核对")
        print(f"打包通过，构建提交 {before[0]}。交付前仍须验证实际功能。")


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, subprocess.CalledProcessError) as error:
        sys.exit(f"交付检查未通过，{error}")
