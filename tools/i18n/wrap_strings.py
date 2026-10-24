"""
화면에 보이는 한국어 문자열 리터럴을 t("…")로 감싸고, 번역 원문 목록(app/src/main/assets/i18n/ko.json)을 만든다.

사용:  python tools/i18n/wrap_strings.py          # 실제로 바꿈
       python tools/i18n/wrap_strings.py --dry    # 바뀔 목록만 출력
       python tools/i18n/wrap_strings.py --rebuild  # 원문 목록(ko.json)을 처음부터 다시 만듦

- "…${expr}…" 같은 문자열 템플릿은 t("…%1$s…", expr) 로 바꾼다.
- 데이터로 저장되는 값(보관 위치·분류·정렬 이름 등, CODES)과 인식용 사전 파일(SKIP_FILES)은 건드리지 않는다.
  이런 값은 화면에 보일 때 storageLabel()/categoryName() 같은 함수로 번역한다.
- 이미 t( 로 감싼 문자열은 다시 감싸지 않으므로 여러 번 돌려도 된다.
"""
import json, os, re, sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
SRC = os.path.join(ROOT, "app/src/main/java/com/yeoncompany/fridgealert")
OUT = os.path.join(ROOT, "app/src/main/assets/i18n/ko.json")

SKIP_FILES = {"ReceiptParser.kt", "ExpiryDateParser.kt", "BarcodeLookup.kt", "FoodDatabase.kt", "I18n.kt", "FoodDictionary.kt", "Regional.kt"}
CODES = {
    "냉장", "냉동", "실온", "전체",
    "유제품", "신선식품", "육류", "수산물", "채소", "과일", "냉동식품", "가공식품", "베이커리", "반찬", "일반",
    "기한순", "등록순", "이름순",
}
HANGUL = re.compile(r"[가-힣]")


def find_literals(s):
    """일반 문자열 리터럴 위치 목록 [(start, end)] — 주석·문자·원시 문자열(\"\"\") 제외, 템플릿 안 중첩 문자열 처리"""
    res = []
    i, n = 0, len(s)
    while i < n:
        c = s[i]
        if s.startswith("//", i):
            i = s.find("\n", i)
            if i == -1: break
            continue
        if s.startswith("/*", i):
            i = s.find("*/", i) + 2
            continue
        if s.startswith('"""', i):
            i = s.find('"""', i + 3) + 3
            continue
        if c == "'":
            j = i + 1
            while s[j] != "'":
                j += 2 if s[j] == "\\" else 1
            i = j + 1
            continue
        if c == '"':
            j = i + 1
            while True:
                if s[j] == "\\":
                    j += 2
                elif s.startswith("${", j):
                    depth, j = 1, j + 2
                    while depth:
                        if s[j] == '"':  # 템플릿 안 문자열
                            k = j + 1
                            while s[k] != '"':
                                k += 2 if s[k] == "\\" else 1
                            j = k + 1
                            continue
                        if s[j] == "{": depth += 1
                        elif s[j] == "}": depth -= 1
                        j += 1
                elif s[j] == '"':
                    break
                else:
                    j += 1
            res.append((i, j + 1))
            i = j + 1
            continue
        i += 1
    return res


def convert(body):
    """리터럴 내용(따옴표 제외) → (런타임 원문, 코틀린 포맷 문자열, 인자 목록)"""
    fmt, args, runtime = [], [], []
    i, n = 0, len(body)
    while i < n:
        c = body[i]
        if c == "\\":
            esc = body[i:i + 2]
            fmt.append(esc)
            runtime.append({"\\n": "\n", "\\t": "\t", '\\"': '"', "\\\\": "\\", "\\$": "$", "\\'": "'"}.get(esc, esc[1]))
            i += 2
        elif body.startswith("${", i):
            depth, j = 1, i + 2
            while depth:
                if body[j] == '"':
                    k = j + 1
                    while body[k] != '"':
                        k += 2 if body[k] == "\\" else 1
                    j = k + 1
                    continue
                if body[j] == "{": depth += 1
                elif body[j] == "}": depth -= 1
                j += 1
            args.append(body[i + 2:j - 1])
            ph = "%" + str(len(args)) + "$s"
            fmt.append(ph.replace("$", "\\$"))
            runtime.append(ph)
            i = j
        elif c == "$" and i + 1 < n and (body[i + 1].isalpha() or body[i + 1] == "_"):
            j = i + 1
            while j < n and (body[j].isalnum() or body[j] == "_"):
                j += 1
            args.append(body[i + 1:j])
            ph = "%" + str(len(args)) + "$s"
            fmt.append(ph.replace("$", "\\$"))
            runtime.append(ph)
            i = j
        elif c == "%":
            fmt.append("%%")
            runtime.append("%%")
            i += 1
        else:
            fmt.append(c)
            runtime.append(c)
            i += 1
    return "".join(runtime), "".join(fmt), args


def unescape(body):
    """이미 t()로 감싼 리터럴(포맷 문자열 그대로) → 런타임 원문. % 는 그대로 둔다."""
    out, i = [], 0
    while i < len(body):
        if body[i] == "\\":
            esc = body[i:i + 2]
            out.append({"\\n": "\n", "\\t": "\t", '\\"': '"', "\\\\": "\\", "\\$": "$", "\\'": "'"}.get(esc, esc[1]))
            i += 2
        else:
            out.append(body[i]); i += 1
    return "".join(out)


def main():
    dry = "--dry" in sys.argv
    keys = {}
    if os.path.exists(OUT) and "--rebuild" not in sys.argv:
        keys = json.load(open(OUT, encoding="utf-8"))
    for name in sorted(os.listdir(SRC)):
        if not name.endswith(".kt") or name in SKIP_FILES:
            continue
        path = os.path.join(SRC, name)
        s = open(path, encoding="utf-8").read()
        out, last, changed = [], 0, 0
        for a, b in find_literals(s):
            body = s[a + 1:b - 1]
            if not HANGUL.search(body):
                continue
            before = s[max(0, a - 2):a]
            if before.endswith("t(") and (a < 3 or not (s[a - 3].isalnum() or s[a - 3] == "_")):
                key = unescape(body)
                keys[key] = key
                continue
            runtime, fmt, args = convert(body)
            if runtime.replace("%%", "%") in CODES and not args:
                continue
            keys[runtime] = runtime
            call = 't("' + fmt + '"' + "".join(", " + x for x in args) + ")"
            out.append(s[last:a]); out.append(call); last = b
            changed += 1
            if dry:
                print(f"{name}: {runtime!r}" + (f"  args={args}" if args else ""))
        out.append(s[last:])
        if changed and not dry:
            open(path, "w", encoding="utf-8").write("".join(out))
        print(f"== {name}: {changed}", file=sys.stderr)
    for c in CODES:  # storageLabel()/categoryName()/sortLabel()로 번역되는 값
        keys[c] = c
    if not dry:
        os.makedirs(os.path.dirname(OUT), exist_ok=True)
        json.dump(dict(sorted(keys.items())), open(OUT, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    print(f"total keys {len(keys)}", file=sys.stderr)


if __name__ == "__main__":
    main()
