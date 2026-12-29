"""Check PR provenance without executing or importing anything from the PR."""
import json
import os
import re
import subprocess
from pathlib import Path

CONFIRM = re.compile(r"^- \[[xX]\] 我确认本次贡献未使用 Claude 或 Anthropic 相关服务。\s*$", re.M)
SERVICE = re.compile(r"\b(?:claude|anthropic)\b", re.I)
CREDIT = re.compile(r"^(?:co-authored-by:|signed-off-by:|generated (?:by|with)|assisted-by:).*", re.I | re.M)
INTEGRATION = re.compile(r"^\+.*(?:anthropics/claude|@anthropic-ai/|ANTHROPIC_API_KEY|CLAUDE_CODE_OAUTH_TOKEN|api\.anthropic\.com)", re.M | re.I)


def check(pr, commits, files):
    if not CONFIRM.search(pr["body"] or ""):
        return "请勾选拉取请求模板中的贡献确认项"
    if len(commits) != pr["commits"] or len(files) != pr["changed_files"]:
        return "无法检查全部变更，请拆分拉取请求"
    if SERVICE.search(pr["user"]["login"]):
        return "请复核提交账号"
    if not commits or commits[-1]["sha"] != pr["head"]["sha"]:
        return "提交已更新，请等待新检查"
    for entry in commits:
        commit = entry["commit"]
        identities = [(entry.get(role) or {}).get("login", "") for role in ("author", "committer")]
        for role in ("author", "committer"):
            person = commit.get(role) or {}
            identities.extend([person.get("name"), person.get("email")])
        if any(SERVICE.search(s or "") for s in identities + CREDIT.findall(commit["message"])):
            return "提交署名不符合贡献规则"
    for file in files:
        if file["status"] == "removed":
            continue
        path = Path(file["filename"].lower())
        if ".claude" in path.parts or path.name in {"claude.md", ".claude.json"}:
            return "请移除 Claude 配置"
        if path.parts[:2] == (".github", "workflows") or path.name in {"action.yml", "action.yaml", "package.json"}:
            if "patch" not in file or INTEGRATION.search(file["patch"]):
                return "请复核自动化集成配置"


def pages(endpoint):
    result = subprocess.check_output(["gh", "api", "--paginate", "--slurp", endpoint + "?per_page=100"])
    return [item for page in json.loads(result) for item in page]


if __name__ == "__main__":
    pr = json.loads(Path(os.environ["GITHUB_EVENT_PATH"]).read_text())["pull_request"]
    base = f"repos/{os.environ['GITHUB_REPOSITORY']}/pulls/{int(pr['number'])}"
    reason = check(pr, pages(base + "/commits"), pages(base + "/files"))
    if reason:
        raise SystemExit(reason)
