#!/usr/bin/env python3
"""Demonstrate MySQL GRANT/REVOKE on a single table using a temporary user.

Never drops databases/tables or modifies existing accounts. Requires a private
admin option file (outside the project) passed via --admin-config.
"""
import argparse
import json
import os
import re
import secrets
import subprocess
import sys
import tempfile
from pathlib import Path

DB_RE = re.compile(r"^[A-Za-z][A-Za-z0-9_]{0,63}$")


def run_mysql(mysql, admin_config, sql, extra=None):
    cmd = [mysql, "--defaults-extra-file=" + admin_config]
    if extra:
        cmd.extend(extra)
    cmd.extend(["-N", "-B"])
    proc = subprocess.run(cmd, input=sql, text=True, capture_output=True, shell=False, timeout=30)
    return proc.returncode, proc.stdout, proc.stderr


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--mysql", default="mysql")
    parser.add_argument("--admin-config", required=True)
    parser.add_argument("--database", required=True)
    args = parser.parse_args()
    project = Path(__file__).resolve().parents[1]
    if Path(args.admin_config).resolve().is_relative_to(project):
        print("admin config must stay outside the project")
        return 2

    if not DB_RE.match(args.database):
        print("invalid database name")
        return 2
    if not os.path.isfile(args.admin_config):
        print("admin config not found")
        return 2

    db = args.database
    checks = []
    created = False
    removed = False
    user = "campus_demo_" + secrets.token_hex(6)
    password = secrets.token_hex(24)
    host = "localhost"

    rc, out, _ = run_mysql(args.mysql, args.admin_config,
                           "SELECT COUNT(*) FROM information_schema.tables "
                           "WHERE table_schema='%s' AND table_name='category';" % db)
    if rc != 0 or out.strip() != "1":
        print("category table not found")
        return 1
    checks.append({"step": "category_exists", "ok": True})

    tmpdir = tempfile.mkdtemp(prefix="campus_demo_")
    cred_path = os.path.join(tmpdir, "client.cnf")
    try:
        with open(cred_path, "w", encoding="utf-8") as fh:
            fh.write("[client]\nuser=%s\npassword=%s\nhost=%s\n" % (user, password, host))
        try:
            os.chmod(cred_path, 0o600)
        except OSError:
            pass

        create_sql = "CREATE USER '%s'@'%s' IDENTIFIED BY '%s';" % (user, host, password)
        rc, _, _ = run_mysql(args.mysql, args.admin_config, create_sql)
        if rc != 0:
            print("create user failed")
            return 1
        created = True
        checks.append({"step": "create_user", "ok": True})

        grant_sql = "GRANT SELECT ON `%s`.`category` TO '%s'@'%s';" % (db, user, host)
        rc, _, _ = run_mysql(args.mysql, args.admin_config, grant_sql)
        checks.append({"step": "grant_select", "ok": rc == 0})

        rc, _, _ = run_mysql(args.mysql, cred_path, "SELECT COUNT(*) FROM `%s`.`category`;" % db)
        checks.append({"step": "select_allowed", "ok": rc == 0})

        revoke_sql = "REVOKE SELECT ON `%s`.`category` FROM '%s'@'%s';" % (db, user, host)
        rc, _, _ = run_mysql(args.mysql, args.admin_config, revoke_sql)
        checks.append({"step": "revoke_select", "ok": rc == 0})

        rc, _, _ = run_mysql(args.mysql, cred_path, "SELECT COUNT(*) FROM `%s`.`category`;" % db)
        checks.append({"step": "select_denied", "ok": rc != 0})
    finally:
        if created:
            drop_sql = "DROP USER '%s'@'%s';" % (user, host)
            rc, _, _ = run_mysql(args.mysql, args.admin_config, drop_sql)
            removed = rc == 0
        try:
            os.remove(cred_path)
        except OSError:
            pass
        try:
            os.rmdir(tmpdir)
        except OSError:
            pass

    for c in checks:
        print("%s: %s" % (c["step"], "PASS" if c["ok"] else "FAIL"))
    print("temporary_user_removed: %s" % removed)

    report = {"database": db, "checks": checks, "temporary_user_removed": removed}
    (project / "runtime").mkdir(exist_ok=True)
    with open(project / "runtime/permissions-demo.json", "w", encoding="utf-8") as fh:
        json.dump(report, fh, indent=2)
    return 0 if all(c["ok"] for c in checks) and removed else 1


if __name__ == "__main__":
    try:
        sys.exit(main())
    except Exception:
        print("Permission demonstration failed; credentials and SQL diagnostics suppressed.")
        sys.exit(1)
