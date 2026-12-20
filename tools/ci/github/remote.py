"""Fixed GitHub.com endpoints. Discard response bodies on errors, never log tokens."""
import json
import os
import re
import subprocess
import time

PROJECT = "xORex-LC/ioc-extractor"


def repository(env):
    # A pilot checkout uses its own inventory. Local overrides are ignored in Actions.
    target = (env["GITHUB_REPOSITORY"] if env.get("GITHUB_ACTIONS") == "true"
              else env.get("ISSUE_TEST_REPOSITORY", PROJECT))
    if not re.fullmatch(r"[a-zA-Z0-9][a-zA-Z0-9-]{0,38}/[a-zA-Z0-9_.-]{1,100}", target) or ".." in target:
        raise ValueError("Invalid repository identity")
    return target


REPO = repository(os.environ)


class RemoteError(Exception):
    """The operation may have reached GitHub. Never retry a write implicitly."""


class Reader:
    def __init__(self, budget=60):
        self.deadline = time.monotonic() + budget

    def _api(self, endpoint, method="GET", data=None, projection=None):
        if method != "GET" or data is not None:
            if not (method == "POST" and endpoint == "issues" and isinstance(data, dict)
                    and set(data) == {"title", "body"} and all(isinstance(v, str) for v in data.values())):
                raise ValueError("Only issue creation with title and body is allowed")
        args = ["gh", "api", "--hostname", "github.com", "--method", method,
                f"repos/{REPO}/{endpoint}"]
        if projection:
            args += ["--jq", projection]
        if data is not None:
            args += ["--input", "-"]
        try:
            result = subprocess.run(
                args, input=json.dumps(data).encode() if data is not None else b"",
                env={**os.environ, "GH_PROMPT_DISABLED": "1", "GH_DEBUG": ""},
                stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, check=True,
                timeout=min(20, self.deadline - time.monotonic()))
            return json.loads(result.stdout)
        except (OSError, subprocess.SubprocessError, ValueError) as error:
            raise RemoteError(f"GitHub {method} unavailable or invalid response") from error

    def _pages(self, endpoint, projection=None):
        # Never follow URLs supplied in issue data or in a response header.
        sep = "&" if "?" in endpoint else "?"
        for n in range(1, 101):
            page = self._api(f"{endpoint}{sep}per_page=100&page={n}", projection=projection)
            if projection:
                length, items = page["count"], page["items"]
            else:
                length, items = len(page), page
            if not isinstance(items, list) or not 0 <= len(items) <= length <= 100:
                raise RemoteError("Invalid page")
            yield from items
            if length < 100:
                return
        raise RemoteError("Incomplete inventory")

    def labels(self):
        return {r["name"]: [r["color"], r["description"]] for r in self._pages("labels")}

    def issues(self, metadata=False):
        projection = None
        if metadata:
            projection = ('{count:length, items:[.[] | select(has("pull_request")|not) | '
                          '{number,updated_at,state,comments}]}')
        result = {}
        for item in self._pages("issues?state=all&sort=created&direction=asc", projection):
            if "pull_request" in item:
                continue
            n = item["number"]
            if type(n) is not int or n <= 0 or n in result or item["state"] not in ("open", "closed"):
                raise RemoteError("Inconsistent issue inventory")
            result[n] = item
        return result
