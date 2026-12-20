import datetime as dt
import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import Mock

import 简报发布确认 as publisher


class PublishTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.site = Path(temp.name)
        self.state = self.site / 'state.json'
        self.marker = self.site / publisher.MARKER
        start = dt.datetime.now(publisher.ZONE).replace(second=0, microsecond=0)
        self.date = start.strftime('%Y-%m-%d')
        self.slot = start.strftime('%Y-%m-%d@%H:%M')
        self.run = {'edition': 'morning', 'status': 'triggered', 'at': start.isoformat()}
        self.content = f'var ISSUE_KEY = "{self.date}#37#morning";'
        self.snapshot = (self.content + '</html>').encode()
        (self.site / 'archive').mkdir()
        (self.site / 'web-assets').mkdir()
        self.file = self.site / 'archive' / (self.date + '_0823.html')
        self.file.write_bytes(self.snapshot)
        (self.site / 'web-assets/briefing.abcd.js').write_text(self.content)
        (self.site / 'morning.html').write_text('<script src="web-assets/briefing.abcd.js"></script></html>')

    def check(self, read):
        self.state.write_text(json.dumps({'runs': {self.slot: self.run}}))
        publisher.publish(self.site, self.state, read=read)
        return json.loads(self.marker.read_text())

    def test_only_after_verified_archive(self):
        self.assertEqual({}, self.check(Mock(return_value=b'previous')))
        read = Mock(return_value=self.snapshot)
        confirmed = self.check(read)
        self.assertEqual(37, confirmed['morning']['issue'])
        self.assertEqual(confirmed, self.check(read))
        read.assert_called_once()

    def test_skip_and_old_edition(self):
        read = Mock()
        self.run['edition'] = 'evening'
        self.assertEqual({}, self.check(read))
        self.run['status'] = 'skipped'
        self.assertTrue(self.check(read)['evening']['skipped'])
        read.assert_not_called()

    def test_unfinished_or_stale(self):
        read = Mock()
        self.file.write_bytes(self.snapshot[:-7])
        self.assertEqual({}, self.check(read))
        self.file.write_bytes(self.snapshot.replace(b'#37', b'#36'))
        self.assertEqual({}, self.check(read))
        read.assert_not_called()


if __name__ == '__main__':
    unittest.main()
