import unittest
from pathlib import Path

from check_contribution import check


class PolicyTest(unittest.TestCase):
    def setUp(self):
        template = Path(__file__).resolve().parents[1] / ".github/pull_request_template.md"
        self.pr = dict(body=template.read_text().replace("[ ]", "[x]"), user={"login": "tester"},
                       commits=1, changed_files=1, head={"sha": "abc"})
        self.entry = {"sha": "abc", "commit": {"message": "Document Claude policy"}}
        self.file = dict(filename="README.md", status="modified")

    def result(self):
        return check(self.pr, [self.entry], [self.file])

    def test_documentation(self):
        self.assertIsNone(self.result())
        self.pr["body"] = None
        self.assertIsNotNone(self.result())

    def test_attribution(self):
        self.entry["commit"]["message"] += "\nCo-authored-by: Claude <noreply@anthropic.com>"
        self.assertIsNotNone(self.result())

    def test_actor(self):
        self.entry["author"] = {"login": "claude[bot]"}
        self.assertIsNotNone(self.result())

    def test_integration(self):
        self.file.update(filename=".github/workflows/ci.yml", patch="+ uses: anthropics/claude-code-action@v1")
        self.assertIsNotNone(self.result())
        self.file.update(filename=".claude/settings.json")
        self.assertIsNotNone(self.result())
        self.file.update(status="removed")
        self.assertIsNone(self.result())

    def test_stale_head(self):
        self.entry["sha"] = "def"
        self.assertIsNotNone(self.result())

    def test_partial_response(self):
        self.pr["commits"] = 251
        self.assertIsNotNone(self.result())
