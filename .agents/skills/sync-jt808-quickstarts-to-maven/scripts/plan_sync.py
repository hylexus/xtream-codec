#!/usr/bin/env python3
"""比较两个工作树中的 JT/T 808 示例文件，输出只读同步计划。"""

import argparse
import filecmp
import json
import subprocess
from pathlib import Path
from xml.etree import ElementTree


SOURCE_SUBDIR = Path("quick-start/jt")
SOURCE_TREES = ("src/main/java", "src/main/resources", "src/test/java", "src/test/resources")
STORAGE = "jt-808-server-quick-start-with-storage"
GENERATED_UI = Path("src/main/resources/static/quickstart-ui")
MAVEN_NS = {"m": "http://maven.apache.org/POM/4.0.0"}


def git(root, *args):
    return subprocess.check_output(
        ["git", "--no-optional-locks", "-C", str(root), *args], text=True
    )


def local_path(root, rel):
    path = root / rel
    if not path.resolve().is_relative_to(root):
        raise ValueError(f"路径指向仓库外部：{path}")
    return path


def project_files(root, *paths):
    """包含暂存和未暂存的业务源码，跳过已删除文件和生成的 UI。"""
    names = git(root, "ls-files", "-z", "--cached", "--others", "--exclude-standard", "--", *paths)
    for name in sorted(set(names.split("\0")) - {""}):
        rel = Path(name)
        if f"/{GENERATED_UI.as_posix()}/" in f"/{rel.as_posix()}":
            continue
        if any(part == ".env" or part.startswith(".env.") for part in rel.parts):
            continue
        if local_path(root, rel).is_file():
            yield rel


def source_modules(source):
    modules = []
    for path in project_files(source, str(SOURCE_SUBDIR)):
        directory = path.parent
        if (directory.parent == SOURCE_SUBDIR and directory.name.startswith("jt-808-")
                and path.name == f"{directory.name}.gradle.kts"):
            modules.append(directory.name)
    return modules


def repository_snapshot(root, paths):
    return {
        "path": str(root),
        "head": git(root, "rev-parse", "HEAD").strip(),
        "status": git(root, "status", "--porcelain=v1", "-uall", "--", *paths).splitlines(),
    }


def source_versions(source):
    keys = ("projectVersion", "defaultJavaVersion", "defaultSpringBootBomVersion")
    entries = dict(
        line.split("=", 1)
        for line in (source / "gradle.properties").read_text(encoding="utf-8").splitlines()
        if "=" in line and line.split("=", 1)[0] in keys
    )
    return {key: entries[key].strip() for key in keys}


def inspect_module(source, target, module):
    src = SOURCE_SUBDIR / module
    dst = Path(module)
    source_files = {file.relative_to(src) for file in project_files(source, *(str(src / p) for p in SOURCE_TREES))}
    target_files = {file.relative_to(dst) for file in project_files(target, *(str(dst / p) for p in SOURCE_TREES))}
    result = {"add": [], "update": [], "target_only_review": [], "identical_count": 0}
    for rel in sorted(source_files | target_files):
        if rel not in source_files:
            result["target_only_review"].append(rel.as_posix())
        elif rel not in target_files:
            result["add"].append(rel.as_posix())
        elif not filecmp.cmp(local_path(source, src / rel), local_path(target, dst / rel), shallow=False):
            result["update"].append(rel.as_posix())
        else:
            result["identical_count"] += 1
    pom = local_path(target, dst / "pom.xml")
    result["pom"] = "review" if pom.is_file() else "add"
    if pom.is_file():
        project = ElementTree.parse(pom)
        result["pom_versions"] = {
            key: project.findtext(f"m:properties/m:{key}", namespaces=MAVEN_NS)
            for key in ("java.version", "spring-boot.version", "xtream-codec.version")
        }
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", type=Path, default=Path(__file__).resolve().parents[4])
    parser.add_argument("--target", type=Path)
    parser.add_argument("--module", action="append", help="只检查该模块，可重复传入。")
    args = parser.parse_args()
    source = args.source.resolve()
    target = (args.target or source.with_name("jt-808-quick-start")).resolve()
    try:
        if source == target:
            raise ValueError("源和目标必须是两个不同的工作树。")
        for root in (source, target):
            if Path(git(root, "rev-parse", "--show-toplevel").strip()).resolve() != root:
                raise ValueError(f"请指定 Git 工作树根目录：{root}")
        available = source_modules(source)
        modules = list(dict.fromkeys(args.module or available))
        if not modules or set(modules) - set(available):
            raise ValueError(f"请选择存在的 JT/T 808 Java 模块：{', '.join(available)}")
        companion = [STORAGE, f"{STORAGE}-ui"] if any(name.startswith(f"{STORAGE}-") for name in modules) else []
        scope = modules + companion
        source_scope = [str(SOURCE_SUBDIR / name) for name in scope]
        source_scope += ["gradle.properties", "build.gradle.kts", "settings.gradle.kts"]
        plan = {
            "source": repository_snapshot(source, source_scope),
            "target": repository_snapshot(target, [*scope, "pom.xml", "README.md", "mise.toml"]),
            "source_versions": source_versions(source),
            "modules": {name: inspect_module(source, target, name) for name in modules},
            "companion_dirs_to_review": companion,
        }
    except (OSError, ValueError, KeyError, subprocess.CalledProcessError, ElementTree.ParseError) as error:
        parser.exit(1, f"无法生成同步计划：{error}\n")
    print(json.dumps(plan, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
