#!/usr/bin/env python3
"""وارسی سریع ساختار فایل‌های Kotlin (بدون کامپایل): تعادل پرانتز و آکولاد و کروشه، و بسته‌شدن رشته‌ها.
اشتباه‌های ویرایش دستی (آکولاد جامانده، رشتهٔ باز) را در چند ثانیه پیدا می‌کند؛ جای کامپایل را نمی‌گیرد.
استفاده: python3 tools/check-structure.py [پوشه]   (پیش‌فرض: app/src)"""
import sys, pathlib

PAIRS = {')': '(', '}': '{', ']': '['}

def check(text):
    """None اگر سالم است، وگرنه (شمارهٔ خط، پیام)"""
    stack = []          # (نویسه، خط)
    i, n, line = 0, len(text), 1
    # حالت‌ها: پشتهٔ قالب‌های رشته؛ هر عضو: عمق آکولاد داخل ${ }
    tmpl = []
    def skip_string(i, line, raw):
        """از ابتدای محتوای رشته تا بسته‌شدن؛ (i, line, ended_by_template)"""
        while i < n:
            c = text[i]
            if c == '\n':
                line += 1
                if not raw:
                    return None, line, False
            if not raw and c == '\\':
                i += 2; continue
            if raw and text.startswith('"""', i):
                while text.startswith('"', i + 3): i += 1   # """" پایان
                return i + 3, line, False
            if not raw and c == '"':
                return i + 1, line, False
            if c == '$' and i + 1 < n and text[i + 1] == '{':
                return i + 2, line, True
            i += 1
        return None, line, False

    pending = None  # حالت ادامهٔ رشته بعد از بسته‌شدن ${ }
    while i < n:
        c = text[i]
        if c == '\n':
            line += 1; i += 1; continue
        if text.startswith('//', i):
            while i < n and text[i] != '\n': i += 1
            continue
        if text.startswith('/*', i):
            depth = 1; i += 2
            while i < n and depth:
                if text.startswith('/*', i): depth += 1; i += 2
                elif text.startswith('*/', i): depth -= 1; i += 2
                else:
                    if text[i] == '\n': line += 1
                    i += 1
            continue
        if text.startswith('"""', i) or c == '"':
            raw = text.startswith('"""', i)
            start_line = line
            j = i + (3 if raw else 1)
            while True:
                j2, line, tpl = skip_string(j, line, raw)
                if j2 is None:
                    return start_line, 'رشته بسته نشده'
                if tpl:
                    # داخل ${ ... } کد عادی است؛ آکولاد را می‌شماریم تا برسیم به } مطابق
                    depth, k = 1, j2
                    # ساده: کد داخل قالب را با همین تابع بازگشتی وارسی نمی‌کنیم، فقط آکولاد می‌شماریم
                    while k < n and depth:
                        ch = text[k]
                        if ch == '\n': line += 1
                        if ch == '"':
                            # رشتهٔ تودرتو
                            kk, line, t2 = skip_string(k + 1, line, False)
                            if kk is None: return start_line, 'رشتهٔ تودرتو بسته نشده'
                            k = kk if not t2 else kk  # تودرتوی عمیق‌تر نادر است
                            continue
                        if ch == '{': depth += 1
                        elif ch == '}': depth -= 1
                        k += 1
                    if depth: return start_line, 'قالب ${ } بسته نشده'
                    j = k
                    continue
                i = j2
                break
            continue
        if c == "'":
            # نویسه: 'a' یا '\n' یا 'A'
            j = i + 1
            if j < n and text[j] == '\\':
                j += 2
                while j < n and text[j] != "'" and text[j] != '\n': j += 1
            else:
                j += 1
            if j < n and text[j] == "'": i = j + 1
            else: i += 1
            continue
        if c in '({[':
            stack.append((c, line))
        elif c in ')}]':
            if not stack: return line, f'«{c}» اضافه'
            o, ol = stack.pop()
            if o != PAIRS[c]: return line, f'«{c}» با «{o}» خط {ol} جور نیست'
        i += 1
    if stack:
        o, ol = stack[-1]
        return ol, f'«{o}» بسته نشده'
    return None

def main():
    root = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else 'app/src')
    bad = 0
    files = sorted(root.rglob('*.kt'))
    for f in files:
        r = check(f.read_text(encoding='utf-8'))
        if r:
            bad += 1
            print(f'{f}:{r[0]}: {r[1]}')
    print(f'{len(files)} فایل بررسی شد؛ {bad} مشکل')
    sys.exit(1 if bad else 0)

if __name__ == '__main__':
    main()
