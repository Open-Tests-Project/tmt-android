#!/usr/bin/env python3
"""Copy the app's own texts from the iOS app into Strings.kt.

    python3 scripts/copy_texts.py [COMMIT]

The sentences of the two apps are the same sentences. They are written in
the iOS app (tmt/App/AppStrings.swift of tmt-ios, looked for next to this
repository), in English and Italian, and this script writes them again as
Kotlin, from COMMIT of that repository (default: origin/main). A sentence
that changes is changed there and copied again, never edited in Strings.kt.

Android's own, kept in this script: the word for a stylus and for a tablet,
where iOS names Apple's; and three texts that iOS has as signs or as the
system's words. Also kept here, until the iOS app has them at COMMIT: the
four texts of the time point, in the words of the IAT's apps. From the
commit that has them, the iOS app's sentences are the ones copied. An address of tmt-ios on GitHub becomes tmt-android's. The
script stops when a copied sentence still names something of Apple's.

The texts of a test (instructions, part titles) are not here: they are in
the test files, which are shared files.
"""
import re
import subprocess
import sys
from pathlib import Path

APP = Path(__file__).resolve().parent.parent
IOS = str(APP.parent / "tmt-ios")
COMMIT = sys.argv[1] if len(sys.argv) > 1 else "origin/main"
OUT = APP / "app" / "src" / "main" / "kotlin" / "com" / "zsimolabs" / "tmt" / "app" / "Strings.kt"

swift=subprocess.run(['git','-C',IOS,'show',COMMIT+':tmt/App/AppStrings.swift'],capture_output=True,text=True,check=True).stdout
commit=subprocess.run(['git','-C',IOS,'rev-parse','--short',COMMIT],capture_output=True,text=True,check=True).stdout.strip()
head=swift[:swift.index('    let licenceAlertTitle')]
fields=re.findall(r'^\s+var (\w+): (\[String\]|String)\s*$',head,re.M)
licence=re.search(r'let licenceAlertMessage = (".*")\n',swift)[1]
def block(name):
    key=f'static let {name} = AppStrings('
    start=swift.index(key)+len(key)
    end=swift.index('")\n',start)+1
    return swift[start:end]
def values(text):
    out={}; i=0
    pat=re.compile(r'\s*(\w+):\s*')
    while True:
        m=pat.match(text,i)
        if not m: break
        name=m[1]; i=m.end()
        def string(i):
            assert text[i]=='"',(name,text[i:i+40]); j=i+1; buf=''
            while text[j]!='"':
                if text[j]=='\\': buf+=text[j:j+2]; j+=2
                else: buf+=text[j]; j+=1
            return buf,j+1
        if text[i]=='[':
            i+=1; items=[]
            while True:
                while text[i] in ' \n,': i+=1
                if text[i]==']': i+=1; break
                v,i=string(i); items.append(v)
            out[name]=items
        else:
            v,i=string(i); out[name]=v
        while i<len(text) and text[i] in ' ,\n': i+=1
        if i>=len(text): break
    return out
en=values(block('english')); it=values(block('italian'))
names=[n for n,_ in fields]
assert list(en)==names and list(it)==names,(set(names)^set(en),set(names)^set(it))
# The time point, until tmt-ios has it at COMMIT: the words of the IAT's apps
# (iat/texts/app.md in the shared repository). A name the iOS app has is the
# iOS app's, and its entry here is not used.
WAITING={
    'timePoint':('Time point','Momento della rilevazione'),
    'timePointNone':('None','Nessuno'),
    'timePointFooter':('A label saved with every session from now on, for example “before”, “after” or “2”. Leave it empty for none.',
                       "Un'etichetta salvata con ogni sessione da ora in poi, per esempio “prima”, “dopo” o “2”. Lasciala vuota per non usarla."),
    'timePoints':('Time points','Momenti della rilevazione'),
}
waiting=[n for n in WAITING if n not in names]
for n in waiting:
    fields.append((n,'String')); en[n],it[n]=WAITING[n]
# Android's own words where the iOS ones name an Apple thing.
ANDROID={'pencil':('Stylus','Pennino')}
for n,(e,i) in ANDROID.items(): en[n]=e; it[n]=i
SAID={' an iPad ':' a tablet ',' un iPad ':' un tablet '}
for d in (en,it):
    for n,v in d.items():
        for old,new in SAID.items():
            d[n]=[x.replace(old,new) for x in v] if isinstance(v,list) else v.replace(old,new)
            v=d[n]
for d in (en,it):
    for v in d.values():
        for x in (v if isinstance(v,list) else [v]):
            assert not any(w in x for w in ('iPad','iPhone','Apple','VoiceOver','iOS')), x
def kt(v): return '"'+v.replace('$','\\$')+'"'
def args(d):
    rows=[]
    for n,t in fields:
        v=d[n]
        if t=='String': rows.append(f'            {n} = {kt(v.replace("Open-Tests-Project/tmt-ios","Open-Tests-Project/tmt-android"))},')
        else: rows.append(f'            {n} = listOf(\n'+''.join(f'                {kt(x)},\n' for x in v)+'            ),')
    return '\n'.join(rows)
out=f'''package com.zsimolabs.tmt.app

import com.zsimolabs.tmt.core.TrailTool
import java.util.Locale
import kotlin.math.roundToLong

/**
 * Text of the app itself, in the languages of the test files. The texts of
 * the test (instructions, part titles) are in the test file, so one choice
 * of language drives both.
 *
 * The sentences are those of the iOS app (`AppStrings.swift` of tmt-ios at
 * {commit}), copied by scripts/copy_texts.py: one that changes there is copied
 * again, not rewritten here. Android's own: the word for a stylus and for
 * a tablet, where iOS names Apple's; this repository's address in place of
 * the iOS app's; and three texts at the end, which iOS has as signs or as
 * the system's words.'''+(f''' The texts of the time point ({", ".join(waiting)}) are not
 * yet in the iOS app at that commit: they are the IAT's, kept in the script
 * until they can be copied.''' if waiting else '')+f'''
 */
class Strings(
'''+''.join(f'    val {n}: {"List<String>" if t!="String" else "String"},\n' for n,t in fields)+f'''    // Android's own.
    val back: String,
    val delete: String,
    val deleteQuestion: String,
) {{
    /** Seconds with one decimal, in the language's own notation: "25.3 s". */
    fun seconds(ms: Double, language: String): String {{
        // Rounded here, so that a few hundredths below zero are written "0.0" and not "-0.0".
        val tenths = (ms / 100).roundToLong()
        return String.format(Locale.forLanguageTag(language), "%.1f", tenths / 10.0) + " s"
    }}

    fun name(tool: TrailTool): String = when (tool) {{
        TrailTool.FINGER -> finger
        TrailTool.PENCIL -> pencil
        TrailTool.POINTER -> pointer
        TrailTool.ASSISTIVE -> assistive
    }}

    companion object {{
        const val SOURCE = "https://github.com/Open-Tests-Project/tmt-android"

        /** The warranty disclaimer is part of the MIT License, so it stays in English as the licence is written. */
        const val LICENCE_TITLE = "MIT License"
        const val LICENCE_TEXT = {licence}
        const val OK = "OK"

        /** Fills the `{{name}}` places of [template]. */
        fun fill(template: String, vararg values: Pair<String, String>): String =
            values.fold(template) {{ text, (name, value) -> text.replace("{{$name}}", value) }}

        fun of(language: String): Strings = if (language == "it") italian else english

        val english = Strings(
{args(en)}
            back = "Back",
            delete = "Delete",
            deleteQuestion = "Delete this session?",
        )

        val italian = Strings(
{args(it)}
            back = "Indietro",
            delete = "Elimina",
            deleteQuestion = "Eliminare questa sessione?",
        )
    }}
}}
'''
OUT.write_text(out)
print(len(fields)-len(waiting), 'texts from tmt-ios', commit, *(['and', len(waiting), 'kept here until it has them:', ', '.join(waiting)] if waiting else []))
