"""使用临时仓库回归交付检查，不操作开发者的工作区或凭据。"""
import contextlib
import io
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import 交付检查 as check


class DeliveryChecks(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name).resolve()
        self.enter(patch.object(check, "ROOT", self.root))
        self.enter(contextlib.redirect_stdout(io.StringIO()))
        git = check.git
        git("init", "-q", "-b", "main")
        git("config", "user.email", "test@example.invalid")
        git("config", "user.name", "交付测试")
        git("config", "commit.gpgsign", "false")
        git("config", "tag.gpgsign", "false")
        self.gradle = self.root / check.GRADLE
        self.gradle.parent.mkdir()
        self.gradle.write_text('versionCode = 9\nversionName = "1.2.3"\n')
        git("add", ".")
        git("commit", "-qm", "稳定版")
        git("tag", "v1.2.3")
        git("switch", "-qc", "develop")
        self.gradle.write_text('versionCode = 10\nversionName = "1.2.3.1"\n')
        git("commit", "-qam", "开发版")
        self.head = check.commit("HEAD")

    def enter(self, manager):
        manager.__enter__()
        self.addCleanup(manager.__exit__, None, None, None)

    def test_old_branch_and_version(self):
        self.gradle.write_text('versionCode = 5\nversionName = "1.2.1"\n')
        with self.assertRaises(ValueError):
            check.baseline()
        check.git("restore", check.GRADLE)
        check.git("switch", "-qc", "fix/old", "main")
        with self.assertRaises(ValueError):
            check.baseline()

    def test_cross_worktree_and_stash(self):
        path = self.root.parent / (self.root.name + " work")
        check.git("worktree", "add", "-q", "--detach", str(path))
        self.addCleanup(check.git, "worktree", "remove", "--force", str(path))
        (path / "新文件").write_text("尚未提交")
        first = next(iter(check.inventory()))
        (path / "新文件").write_text("已有新修改")
        with self.assertRaises(ValueError):
            check.verify_scope([], [first + "=旧内容已确认"])
        check.git("add", ".", cwd=path)
        (path / "新文件").write_text("工作区改动")
        (path / "其他文件").write_text("未跟踪")
        with self.assertRaises(ValueError):
            check.verify_scope([], [])
        check.git("stash", "push", "-qu", cwd=path)
        with self.assertRaises(ValueError):
            check.verify_scope([], [])
        key = check.commit("refs/stash")[:16]
        self.assertIn("额外文件 1", check.inventory()[key])
        check.verify_scope([], [key + "=测试用暂存已核对"])

    def test_unmerged_refs_and_missing_required_commit(self):
        check.git("switch", "-qc", "fix/other")
        (self.root / "改动").write_text("新功能")
        check.git("add", ".")
        check.git("commit", "-qm", "待纳入")
        other = check.commit("HEAD")
        check.git("switch", "-q", "develop")
        check.git("update-ref", "refs/remotes/origin/other", other)
        self.assertIn("refs/remotes/origin/other", check.inventory()[other[:16]])
        with self.assertRaises(ValueError):
            check.verify_scope([other], [other[:16] + "=未完成"])
        check.git("merge", "--ff-only", "fix/other")
        check.verify_scope([other], [])

    def test_gradle_gate_and_dirty_integration(self):
        _, _, snapshot = check.verify_scope([self.head], [])
        with patch.dict(check.os.environ, {check.REVIEW: snapshot}):
            check.verify_scope([], [], gradle=True)
            (self.root / "临时改动").write_text("内容")
            with self.assertRaises(ValueError):
                check.verify_scope([], [], gradle=True)
            check.git("add", ".")
            check.git("commit", "-qm", "构建中发生变更")
            with self.assertRaises(ValueError):
                check.verify_scope([], [], gradle=True)


if __name__ == "__main__":
    unittest.main()
