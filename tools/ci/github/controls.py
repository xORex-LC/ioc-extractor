"""Offline checks for project-specific form fields and advisory pull request feedback."""
import re

from registry import BASE, labels, read_yaml, require

FORMS = {
    "01-bug.yml": ("bug", {"version", "environment", "steps", "expected", "actual"}),
    "02-change.yml": ("enhancement", {"problem", "outcome"}),
    "03-documentation.yml": ("documentation", {"location", "gap"}),
    "04-question.yml": ("question", {"question"}),
}
HEADINGS = ("What changed and why", "Security impact", "Verification", "Merge recommendation")
PRIVATE = BASE + "/security/advisories/new"


def templates(root):
    folder = root / ".github/ISSUE_TEMPLATE"
    known = labels(root)
    config = read_yaml((folder / "config.yml").read_text())
    require(set(p.name for p in folder.iterdir()) == set(FORMS) | {"config.yml"}, "Unexpected template set")
    require(config.get("blank_issues_enabled") is False and
            any(link.get("url") == PRIVATE for link in config["contact_links"]) and
            PRIVATE in (root / ".github/SECURITY.md").read_text(), "Missing private route")
    names = set()
    for path, (label, required) in FORMS.items():
        form = read_yaml((folder / path).read_text())
        require(set(form) == {"name", "description", "labels", "body"} and
                form["labels"] == [label] and label in known and form["description"]
                and form["name"] and form["name"] not in names, "Invalid form header")
        names.add(form["name"])
        require(PRIVATE in form["body"][0]["attributes"]["value"], "Missing private link")
        fields, titles, mandatory = set(), set(), set()
        for item in form["body"]:
            attrs = item["attributes"]
            if item["type"] == "markdown":
                require(set(attrs) == {"value"} and attrs["value"], "Invalid notice")
                continue
            field = item["id"]
            require(item["type"] in ("input", "textarea") and re.fullmatch("[a-z0-9_-]+", field)
                    and field not in fields and attrs["label"] and attrs["label"] not in titles,
                    "Invalid or duplicate field")
            require(set(item) <= {"type", "id", "attributes", "validations"} and
                    set(attrs) <= {"label", "description", "placeholder"} and
                    item.get("validations", {}) in ({}, {"required": True}), "Invalid field attributes")
            fields.add(field)
            titles.add(attrs["label"])
            if item.get("validations", {}).get("required") is True:
                mandatory.add(field)
        require(mandatory == required, "Required fields changed")
    template = (root / ".github/pull_request_template.md").read_text()
    require(PRIVATE in template and tuple(re.findall("^## (.+)$", template, re.M)) == HEADINGS,
            "Missing PR guidance")


def file_hints(files):
    messages = []
    if any(f.split("/")[-1] == "pom.xml" for f in files) and "THIRD-PARTY-NOTICES.txt" not in files:
        messages.append("Run make third-party-notices-check and review licenses and transitive dependencies.")
    if any(f.startswith(("platform/", "adapters/adapter-events-spring/", "adapters/adapter-config-spring-boot/"))
           for f in files):
        messages.append("Review library ownership, consumer compatibility, guides and release impact.")
    if any("adapter-store-jdbc/" in f for f in files):
        messages.append("Review schema migration, recovery after interruption and storage clauses.")
    if any("application.yml" in f or "IocProperties" in f for f in files):
        messages.append("Check configuration compatibility, defaults and operator instructions.")
    return messages
