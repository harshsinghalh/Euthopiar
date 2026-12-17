"""Compare actual DDL, indices and identity, tolerating Room JSON default omission."""
from pathlib import Path
import json

def signature(root):
    path = Path(root, 'schemas/com.euthopiar.data.local.AppDatabase/8.json')
    db = json.loads(path.read_text())["database"]
    return (db["version"], db["identityHash"], db.get("views", []), db["setupQueries"],
            {row["tableName"]: (row["createSql"], [i["createSql"] for i in row.get("indices", [])],
                                row.get("foreignKeys", [])) for row in db["entities"]})

if __name__ == "__main__":
    mobile, desktop = signature("app"), signature("desktop/core-storage")
    if mobile != desktop:
        raise SystemExit("Room schema drift between Android and desktop")
    print("Room", mobile[0], mobile[1], "matches Android DDL")
