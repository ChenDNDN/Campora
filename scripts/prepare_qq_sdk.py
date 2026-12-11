#!/usr/bin/env python3
"""Prepare the official QQ Connect SDK; no credentials are needed."""
import hashlib
import io
from pathlib import Path
import sys
import urllib.request
import zipfile

URL = "https://tangram-1251316161.file.myqcloud.com/files/20261124/3e6a2af1515c450a0fc74d3813564db8.zip"
OUT = Path(__file__).resolve().parents[1] / "app/libs/qq-open-sdk-3.5.20.jar"
LIMIT = 20 * 1024 * 1024
# Observed identical digests in the successful 1.1.1 and 1.1.2 official downloads.
ZIP_SHA256 = "f103555ea97cef85ce57d6f8bce5cdd6a3f67cac422f045fd19f431ddc03c89c"
JAR_SHA256 = "61695ec6f96e03bd1af1be91c85f5f6beed3b581d295e70803e7c0dc1aff7f66"

def require_digest(data, expected, name):
    if hashlib.sha256(data).hexdigest() != expected:
        raise ValueError(f"{name} SHA256 mismatch; refusing unverified SDK")
REQUIRED = {"com/tencent/tauth/Tencent.class", "com/tencent/tauth/IUiListener.class",
            "com/tencent/tauth/AuthActivity.class", "com/tencent/connect/common/AssistActivity.class",
            "com/tencent/connect/UserInfo.class"}

def validate(data):
    if len(data) > LIMIT:
        raise ValueError("Unexpected SDK jar size")
    require_digest(data, JAR_SHA256, "QQ SDK JAR")
    with zipfile.ZipFile(io.BytesIO(data)) as jar:
        if not REQUIRED.issubset(jar.namelist()) or jar.testzip() is not None:
            raise ValueError("QQ SDK jar failed class/integrity validation")

def main():
    if OUT.is_file() and len(sys.argv) == 1:
        data = OUT.read_bytes()
        validate(data)
    else:
        if len(sys.argv) == 2:
            archive = Path(sys.argv[1]).read_bytes()
        else:
            with urllib.request.urlopen(URL, timeout=90) as response:
                archive = response.read(LIMIT + 1)
        if len(archive) > LIMIT:
            raise ValueError("Unexpected SDK archive size")
        require_digest(archive, ZIP_SHA256, "Official QQ SDK ZIP")
        print("Official ZIP SHA256:", hashlib.sha256(archive).hexdigest())
        with zipfile.ZipFile(io.BytesIO(archive)) as z:
            candidates = [f for f in z.infolist() if Path(f.filename).name.startswith("open_sdk_")
                          and "3.5.20" in f.filename and f.filename.endswith(".jar")
                          and f.file_size <= LIMIT]
            if len(candidates) != 1:
                raise ValueError("Expected exactly one official 3.5.20 open_sdk jar")
            data = z.read(candidates[0])
        validate(data)
        OUT.parent.mkdir(parents=True, exist_ok=True)
        tmp = OUT.with_suffix(".tmp")
        tmp.write_bytes(data)
        tmp.replace(OUT)
    print("QQ SDK JAR SHA256:", hashlib.sha256(data).hexdigest())

if __name__ == "__main__":
    main()
