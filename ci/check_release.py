#!/usr/bin/env python3
"""Stops a build with the real key when it still has a test name, or no planned date for the version after it."""
import datetime, re, sys


def problems(gradle, today):
    name = re.search(r'^\s*versionName = "(.*)"', gradle, re.M)
    date = re.search(r'^val nextVersionPlanned = "(.*)"', gradle, re.M)
    if not name or not re.fullmatch(r"\d+\.\d+(\.\d+)?(-beta\d+)?", name[1]):
        yield f"versionName {name and name[1]!r} is not the name of a release, such as 1.0-beta2"
    try:
        planned = datetime.date.fromisoformat(date[1]) if date else None
    except ValueError:
        planned = None
    if planned is None:
        yield "nextVersionPlanned needs a date, such as 2027-01-31"
    elif planned <= today:
        yield f"nextVersionPlanned {planned} is not in the future"


def test():
    def count(name, date):
        return len(list(problems(f'val nextVersionPlanned = "{date}"\n  versionName = "{name}"\n', datetime.date(2027, 1, 1))))
    assert count("1.0-beta2", "2027-01-02") == 0 and count("1.0", "2027-01-02") == 0
    assert count("1.0-beta2-test1", "2027-01-02") == 1 and count("1.0-beta2", "2027-01-01") == 1
    assert count("1.0-beta2", "") == 1 and count("1.0-beta2", "soon") == 1 and count("", "") == 2
    assert len(list(problems("", datetime.date.today()))) == 2


test()
if "--test" not in sys.argv:
    found = list(problems(open("app/build.gradle.kts", encoding="utf-8").read(), datetime.date.today()))
    for line in found:
        print(f"::error::{line}")
    sys.exit(1 if found else 0)
