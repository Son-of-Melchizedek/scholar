import json, pathlib, sys
from playwright.sync_api import sync_playwright

HTML = pathlib.Path("web/scholar.html").resolve()
CHROME = r"C:\Users\Sharon\AppData\Local\hermes\tools\chromium-1248\chrome-win64\chrome.exe"
OUT = pathlib.Path("shots"); OUT.mkdir(exist_ok=True)

def sse(text):
    lines = []
    for i in range(0, len(text), 18):
        chunk = text[i:i+18]
        lines.append("data: " + json.dumps({"choices": [{"delta": {"content": chunk}}]}))
    lines.append("data: [DONE]")
    return "\n\n".join(lines) + "\n\n"

REPLY = ("Good. Before I explain anything: what do you think a derivative measures, in your own words?\n\n"
         "```socratic\n" + json.dumps({
             "topic": "Calculus: derivatives",
             "phase": "diagnostic",
             "subskills": [
                 {"name": "Rate of change", "level": 2},
                 {"name": "Limit definition", "level": 1},
                 {"name": "Chain rule", "level": 0},
             ],
             "focus": "Rate of change",
             "misconceptions": ["said derivative is the slope of a line, not a function"],
             "lastQuestion": "What do you think a derivative measures?"
         }) + "\n```")

results = []
def check(name, ok, detail=""):
    results.append((name, bool(ok), detail))
    print(("PASS " if ok else "FAIL ") + name + ((" :: " + str(detail)[:200]) if not ok else ""))

with sync_playwright() as p:
    b = p.chromium.launch(executable_path=CHROME)
    ctx = b.new_context(viewport={"width": 1280, "height": 900})
    page = ctx.new_page()
    errs = []
    page.on("console", lambda m: errs.append(m.type + ": " + m.text) if m.type == "error" else None)
    page.on("pageerror", lambda e: errs.append("pageerror: " + str(e)))

    # fake provider so the chat is reachable without a key
    page.add_init_script("""
      try {
        localStorage.setItem('scholar.config', JSON.stringify({provider:'custom',kind:'openai',baseURL:'https://mock.provider/v1',model:'mock-1',temperature:0.4,defaultsVersion:'deepseek-v4-flash-private-v1'}));
        sessionStorage.setItem('scholar.apiKey','test-key');
        sessionStorage.setItem('scholar.keyOrigin','https://mock.provider');
      } catch(e) {}
    """)
    def route_handler(route):
        route.fulfill(status=200, headers={"content-type": "text/event-stream", "access-control-allow-origin": "*"},
                      body=sse(REPLY))
    page.route("**/chat/completions", route_handler)

    page.goto(HTML.as_uri())
    page.wait_for_timeout(600)
    check("load: no console errors", not errs, errs[:3])
    check("home: next5 hidden with no data", page.eval_on_selector("#next5", "e => !e.classList.contains('show')"))
    check("chat: socratic panel hidden by default", page.eval_on_selector("#socratic-panel", "e => !e.classList.contains('show')"))

    page.click("text=ASK")
    page.wait_for_timeout(300)
    page.click("#mode-socratic")
    page.wait_for_timeout(300)
    check("socratic: toggle on", page.eval_on_selector("#mode-socratic", "e => e.classList.contains('on')"))
    check("socratic: panel visible", page.eval_on_selector("#socratic-panel", "e => e.classList.contains('show')"))
    check("socratic: label changed", "SOCRATIC" in page.inner_text("#chat-mode-label"))
    check("socratic: chips swapped", "show progress" in page.inner_text("#chat-chips").lower())
    page.screenshot(path=str(OUT / "after-desktop-socratic-empty.png"))

    # send a topic, mock provider streams back a socratic reply with state block
    page.fill("#chat-input", "Teach me derivatives")
    page.click("#chat-send")
    page.wait_for_timeout(1800)
    txt = page.inner_text("#chat-messages")
    check("socratic: reply rendered", "derivative measures" in txt)
    check("socratic: state block stripped from bubble", "socratic" not in txt.lower() and '"subskills"' not in txt)
    panel = page.inner_text("#socratic-panel")
    check("socratic: map shows subskills", "Rate of change" in panel and "Chain rule" in panel)
    check("socratic: map shows percent", "%" in panel)
    check("socratic: map shows phase", "diagnostic" in panel.lower())
    stored = page.evaluate("JSON.parse(localStorage.getItem('scholar.socratic')||'{}')")
    check("socratic: state persisted to localStorage", len(stored.get("subskills", [])) == 3, stored)
    check("socratic: draft cleared after send", page.evaluate("(localStorage.getItem('scholar.draft.general')||'')") == "")
    page.screenshot(path=str(OUT / "after-desktop-socratic-map.png"))

    # draft restore
    page.fill("#chat-input", "half typed question")
    page.wait_for_timeout(200)
    page.reload()
    page.wait_for_timeout(600)
    page.click("text=ASK")
    page.wait_for_timeout(300)
    check("draft: restored after reload", page.input_value("#chat-input") == "half typed question", page.input_value("#chat-input"))
    check("socratic: mode persisted after reload", page.eval_on_selector("#mode-socratic", "e => e.classList.contains('on')"))

    # mentor toggle back
    page.click("#mode-mentor")
    page.wait_for_timeout(200)
    check("mentor: panel hidden again", page.eval_on_selector("#socratic-panel", "e => !e.classList.contains('show')"))
    check("mentor: chips restored", "quiz me" in page.inner_text("#chat-chips").lower())
    page.click("#mode-socratic"); page.wait_for_timeout(200)

    # next5: seed a library course with a cleared stage whose review is due
    seed = [{
        "id": "cx1", "topic": "Options trading", "mission": "m", "difficulty": 55, "realism": 55, "stageCount": 2,
        "deck": "", "syllabus": [
            {"no": "01", "title": "Greeks", "mentor": "M", "mtag": "T", "objective": "Know the Greeks"},
            {"no": "02", "title": "Vol", "mentor": "M", "mtag": "T", "objective": "Price vol"}],
        "lessons": {}, "lessonDiff": {}, "structureTypes": ["Case Study", "Case Study"], "revision": 1,
        "progress": {"xp": 250, "missions": [0], "bosses": {}, "reviews": {"0": {"count": 1, "lastReview": 1, "nextDue": 1}}},
        "created": 1
    }]
    page.evaluate("lib => localStorage.setItem('scholar.library', JSON.stringify(lib))", seed)
    page.reload(); page.wait_for_timeout(700)
    n5 = page.inner_text("#next5")
    check("next5: review card shown", "1 review due" in n5 and "Greeks" in n5, n5)
    check("next5: card visible", page.eval_on_selector("#next5", "e => e.classList.contains('show')"))
    page.screenshot(path=str(OUT / "after-desktop-home-next5.png"))

    # mobile pass
    m = b.new_context(viewport={"width": 390, "height": 844})
    mp = m.new_page()
    merrs = []
    mp.on("pageerror", lambda e: merrs.append(str(e)))
    mp.add_init_script("""
      try {
        localStorage.setItem('scholar.config', JSON.stringify({provider:'custom',kind:'openai',baseURL:'https://mock.provider/v1',model:'mock-1',temperature:0.4,defaultsVersion:'deepseek-v4-flash-private-v1'}));
        localStorage.setItem('scholar.socratic', JSON.stringify({active:true,topic:'Calculus: derivatives',phase:'diagnostic',subskills:[{name:'Rate of change',level:2},{name:'Limit definition',level:1},{name:'Chain rule',level:0}],focus:'Rate of change',misconceptions:['slope of a line'],lastQuestion:'q',updated:Date.now()}));
      } catch(e) {}
    """)
    mp.route("**/chat/completions", route_handler)
    mp.goto(HTML.as_uri()); mp.wait_for_timeout(700)
    mp.screenshot(path=str(OUT / "after-mobile-home.png"))
    mp.click("text=ASK"); mp.wait_for_timeout(400)
    mp.screenshot(path=str(OUT / "after-mobile-chat.png"))
    sw = mp.evaluate("document.documentElement.scrollWidth")
    check("mobile: no horizontal overflow", sw <= 390, sw)
    check("mobile: no page errors", not merrs, merrs[:3])
    check("mobile: socratic map visible", mp.eval_on_selector("#socratic-panel", "e => e.classList.contains('show')"))

    b.close()

fails = [r for r in results if not r[1]]
print("\nTOTAL %d PASS %d FAIL %d" % (len(results), len(results) - len(fails), len(fails)))
sys.exit(1 if fails else 0)
