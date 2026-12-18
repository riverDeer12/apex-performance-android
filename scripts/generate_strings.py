#!/usr/bin/env python3
"""Updates res/values*/strings.xml from the iOS app's Localizable.xcstrings.

Merge mode: the Android files stay as they are (order, comments, plurals,
Android-only strings and attributes) and only these changes are made:

- a <string> or <plurals> whose key is also in the iOS catalog gets the
  catalog's text for that language (when the catalog has one);
- keys listed in android_string_overrides.json keep their Android text (it
  differs on purpose); a warning is printed when iOS changes its text;
- a key that is in the catalog but missing on Android is added only when
  Android uses it: R.string.<name> / R.plurals.<name> / @string/<name> in the
  code, or an API error code (err_<digits>, looked up by name at runtime).
  Other iOS-only keys are listed (--verbose) but not added.

Usage:
    python3 scripts/generate_strings.py <Localizable.xcstrings> <app/src/main/res> [--check] [--verbose]

--check writes nothing: it prints the differences and exits with 1 when the
files would change.
"""
import argparse
import difflib
import html
import json
import os
import re
import sys

LANGUAGES = [('en', 'values'), ('hr', 'values-hr'), ('it', 'values-it'), ('de', 'values-de')]
# Keys whose Android text differs from iOS on purpose (Health Connect instead of
# Apple Health, a count in "Show more"...), with the iOS texts they were checked
# against. The script never changes them and warns when iOS changes its text.
OVERRIDES = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'android_string_overrides.json')
QUANTITIES = ['zero', 'one', 'two', 'few', 'many', 'other']


def resource_name(key):
    """Same as resourceName() in core/util/Strings.kt; placeholders are dropped."""
    key = ' '.join(t for t in key.split(' ') if not t.startswith('%'))
    name = re.sub('_+', '_', re.sub('[^a-z0-9_]', '_', key.lower())).strip('_')
    if name[:1].isdigit():
        name = 'err_' + name
    return name


def convert(value, numbered):
    """iOS format string -> Android string resource text (escaped)."""
    v = value.replace('%lld', '%d').replace('%@', '%s')
    v = re.sub(r'%(\d+)\$lld', r'%\1$d', v)
    v = re.sub(r'%(\d+)\$@', r'%\1$s', v)
    if numbered:
        # Several arguments must be numbered on Android.
        plain = re.findall(r'%[ds]', v)
        if len(plain) > 1:
            i = iter(range(1, 100))
            v = re.sub(r'%([ds])', lambda m: '%%%d$%s' % (next(i), m.group(1)), v)
    v = v.replace('&', '&amp;').replace('<', '&lt;').replace('>', '&gt;')
    v = v.replace('\\', '\\\\').replace("'", "\\'").replace('"', '\\"').replace('\n', '\\n')
    if v.startswith('@') or v.startswith('?'):
        v = '\\' + v
    return v


def unescape(text):
    """Android resource text -> plain text, for comparing values written differently
    (a single argument may be written as %s or %1$s)."""
    text = html.unescape(text)
    text = re.sub(r'\\(.)', lambda m: '\n' if m.group(1) == 'n' else m.group(1), text)
    if len(re.findall(r'%(?:\d+\$)?[ds]', text)) == 1:
        text = re.sub(r'%1\$([ds])', r'%\1', text)
    return text


def like_old(new, old):
    """Keeps numbered arguments (%1$s) when the old text had them, so all languages
    keep the same placeholders."""
    if '%1$' in old and '%1$' not in new:
        i = iter(range(1, 100))
        new = re.sub(r'%([ds])', lambda m: '%%%d$%s' % (next(i), m.group(1)), new)
    return new


def load_catalog(path):
    """name -> {'key': iOS key, 'values': {language: text | {quantity: text}}}."""
    catalog = {}
    for key, entry in json.load(open(path, encoding='utf-8'))['strings'].items():
        name = resource_name(key)
        if not name:
            continue
        values = {}
        for lang, loc in entry.get('localizations', {}).items():
            if 'stringUnit' in loc:
                value = loc['stringUnit'].get('value')
                if value:
                    values[lang] = convert(value, '%' in key)
            elif 'plural' in loc.get('variations', {}):
                plural = {q: convert(u['stringUnit']['value'], '%' in key)
                          for q, u in loc['variations']['plural'].items() if u.get('stringUnit', {}).get('value')}
                if plural:
                    values[lang] = plural
        catalog.setdefault(name, {'key': key, 'values': values})
    return catalog


def used_names(app_dir):
    """String and plural names the Android code (and non-string resources) refer to."""
    names = set()
    pattern = re.compile(r'R\.(?:string|plurals)\.([a-z0-9_]+)|@(?:string|plurals)/([a-z0-9_]+)')
    for root, _, files in os.walk(os.path.join(app_dir, 'src')):
        for f in files:
            if f == 'strings.xml' or not f.endswith(('.kt', '.java', '.xml')):
                continue
            for m in pattern.finditer(open(os.path.join(root, f), encoding='utf-8').read()):
                names.add(m.group(1) or m.group(2))
    return names


STRING_RE = re.compile(r'^(\s*)<string name="([^"]+)"([^>]*)>(.*)</string>(\s*)$')
PLURALS_START_RE = re.compile(r'^(\s*)<plurals name="([^"]+)"([^>]*)>\s*$')
ITEM_RE = re.compile(r'^(\s*)<item quantity="([a-z]+)">(.*)</item>\s*$')


def merge(lines, lang, catalog, addable, overrides, warnings):
    """Returns (new lines, list of (name, old, new))."""
    out, changes, present = [], [], set()

    def catalog_value(name):
        new = catalog.get(name, {}).get('values', {}).get(lang)
        if name in overrides:
            # Android text on purpose: only say when iOS changed its text since.
            recorded = overrides[name].get(lang)
            if new is not None and recorded is not None and recorded != new:
                warnings.append(f'{lang}/{name}: Android-only text, but iOS changed it to: {new}')
            return None
        return new

    i = 0
    while i < len(lines):
        line = lines[i]
        m = STRING_RE.match(line)
        if m:
            indent, name, attrs, text, tail = m.groups()
            present.add(name)
            new = catalog_value(name)
            if isinstance(new, str):
                new = like_old(new, text)
            if isinstance(new, str) and 'translatable="false"' not in attrs and unescape(new) != unescape(text):
                if '%' in new and '%' not in catalog[name]['key'] and 'formatted=' not in attrs:
                    attrs += ' formatted="false"'
                changes.append((name, text, new))
                line = f'{indent}<string name="{name}"{attrs}>{new}</string>{tail}'
            out.append(line)
            i += 1
            continue
        m = PLURALS_START_RE.match(line)
        if m:
            indent, name, _ = m.groups()
            present.add(name)
            block = [line]
            i += 1
            while i < len(lines) and '</plurals>' not in lines[i]:
                block.append(lines[i])
                i += 1
            end = lines[i] if i < len(lines) else f'{indent}</plurals>'
            i += 1
            items, item_indent = {}, indent + '    '
            for l in block[1:]:
                im = ITEM_RE.match(l)
                if im:
                    item_indent = im.group(1)
                    items[im.group(2)] = im.group(3)
            new = catalog_value(name)
            if isinstance(new, dict) and any(unescape(v) != unescape(items.get(q, '')) for q, v in new.items()):
                # Quantities iOS doesn't have (e.g. Italian "many") are kept.
                merged = {**items, **new}
                changes.append((name, items, merged))
                block = [block[0]] + [f'{item_indent}<item quantity="{q}">{merged[q]}</item>'
                                      for q in QUANTITIES if q in merged]
            out.extend(block)
            out.append(end)
            continue
        out.append(line)
        i += 1

    # Keys Android uses that the file doesn't have yet go before </resources>
    # (a language missing in the catalog gets the Croatian text to translate).
    added = []
    for name in sorted(addable - present):
        values = catalog[name]['values']
        value = values.get(lang) or values.get('hr') or convert(catalog[name]['key'], False)
        if isinstance(value, dict):
            added += [f'    <plurals name="{name}">'] + \
                     [f'        <item quantity="{q}">{value[q]}</item>' for q in QUANTITIES if q in value] + \
                     ['    </plurals>']
        else:
            attrs = ' formatted="false"' if '%' in value and '%' not in catalog[name]['key'] else ''
            added.append(f'    <string name="{name}"{attrs}>{value}</string>')
        changes.append((name, None, value))
    if added:
        end = max(n for n, l in enumerate(out) if l.strip() == '</resources>')
        out[end:end] = added
    return out, changes


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('catalog', help='iOS Localizable.xcstrings')
    parser.add_argument('res', help='Android res folder (app/src/main/res)')
    parser.add_argument('--check', action='store_true', help='report differences, write nothing')
    parser.add_argument('--verbose', action='store_true', help='also list keys that are only on one platform')
    parser.add_argument('--record-override', metavar='NAME', action='append', default=[],
                        help='keep the Android text of NAME from now on (stores the current iOS texts in %s)'
                        % os.path.basename(OVERRIDES))
    args = parser.parse_args()

    catalog = load_catalog(args.catalog)
    data = json.load(open(OVERRIDES, encoding='utf-8')) if os.path.exists(OVERRIDES) else {'keys': {}}
    if args.record_override:
        for name in args.record_override:
            data['keys'][name] = {lang: v for lang, v in catalog[name]['values'].items() if lang in dict(LANGUAGES)}
        data['keys'] = dict(sorted(data['keys'].items()))
        with open(OVERRIDES, 'w', encoding='utf-8') as f:
            f.write(json.dumps(data, indent=2, ensure_ascii=False) + '\n')
        print('recorded', ', '.join(args.record_override))
        return
    overrides = data['keys']
    warnings = []
    # res is app/src/main/res; the code is under app/src.
    used = used_names(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(args.res)))))
    base_names = set()
    for line in open(os.path.join(args.res, 'values', 'strings.xml'), encoding='utf-8'):
        m = STRING_RE.match(line) or PLURALS_START_RE.match(line)
        if m:
            base_names.add(m.group(2))
    addable = {n for n in catalog if n in used or re.fullmatch(r'err_\d+', n)}

    changed = False
    for lang, folder in LANGUAGES:
        path = os.path.join(args.res, folder, 'strings.xml')
        original = open(path, encoding='utf-8').read()
        new_lines, changes = merge(original.splitlines(), lang, catalog, addable, overrides, warnings)
        updated = '\n'.join(new_lines) + '\n'
        if updated == original:
            print(f'{folder}: up to date')
            continue
        changed = True
        print(f'{folder}: {len(changes)} change(s)' + ('' if args.check else ', written'))
        if args.check:
            sys.stdout.writelines(difflib.unified_diff(
                original.splitlines(True), updated.splitlines(True),
                f'a/{folder}/strings.xml', f'b/{folder}/strings.xml'))

        else:
            open(path, 'w', encoding='utf-8').write(updated)

    if args.verbose:
        print('Only in the iOS catalog (not added, Android does not use them):')
        for name in sorted(set(catalog) - base_names - addable):
            print('   ', name)
        print('Only on Android (kept):')
        for name in sorted(base_names - set(catalog)):
            print('   ', name)

    for warning in warnings:
        print('WARNING', warning)

    if args.check and changed:
        sys.exit(1)


if __name__ == '__main__':
    main()
