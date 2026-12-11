#!/usr/bin/env python3
"""Validate the upstream-generated compact catalog in a finished APK."""
import gzip
import json
import os
import sys
import zipfile

PREFIX = "assets/glasmio/sfcompose/"
REQUIRED = {"line.3.horizontal", "ellipsis", "checkmark", "chevron.up.chevron.down"}

with zipfile.ZipFile(sys.argv[1]) as apk:
    entries = [i for i in apk.infolist() if i.filename.startswith(PREFIX) and not i.is_dir()]
    assert entries and len({i.filename for i in entries}) == len(entries), "Missing or duplicate assets"
    names = {}
    for line in gzip.decompress(apk.read(PREFIX + "names.sfc")).decode().splitlines():
        parts = line.split("\t", 1)
        names[parts[0]] = parts[-1]
    assert REQUIRED <= names.keys(), f"Missing symbols: {REQUIRED - names.keys()}"
    lines = gzip.decompress(apk.read(PREFIX + "index.sfc")).decode().splitlines()
    assert lines[0] == "GSFC1", "Unknown SFCompose index"
    shards = {}
    records = {}
    for line in lines[1:]:
        path, shard, offset, length = line.split("\t")
        shard, offset, length = map(int, (shard, offset, length))
        if shard not in shards:
            shards[shard] = apk.read(PREFIX + f"{shard}.sfc")
        assert length > 0 and 0 <= offset <= offset + length <= len(shards[shard]), path
        assert path not in records, f"Duplicate index entry: {path}"
        records[path] = (shard, offset, length)
    shard, offset, length = records["symbols/index.json"]
    catalog = json.loads(gzip.decompress(shards[shard][offset:offset + length]))
    symbols = set(catalog["symbols"])
    assert symbols and set(names.values()) <= symbols, "Name lookup references missing symbols"
    assert len(symbols) < 1000, f"Catalog is not compact: {len(symbols)} symbols"
    actual_shards = {i.filename for i in entries if i.filename[len(PREFIX):-4].isdigit() and i.filename.endswith(".sfc")}
    assert actual_shards == {PREFIX + f"{s}.sfc" for s in shards}, "Unreferenced or missing shards"
    print(f"SFCompose canonical symbols: {len(symbols)}")
    print(f"SFCompose name/alias entries: {len(names)}")
    print(f"SFCompose indexed payloads: {len(records)}")
    print(f"SFCompose shards: {len(shards)}")
    print(f"SFCompose bytes in APK (compressed): {sum(i.compress_size for i in entries)}")
    print(f"SFCompose bytes before APK compression: {sum(i.file_size for i in entries)}")
    print(f"APK bytes: {os.path.getsize(sys.argv[1])}")
