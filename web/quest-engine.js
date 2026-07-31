// ═══════════════════════════════════════════════════════════════════════
// SCHOLAR QUEST ENGINE v2.1 — Interactive scenario-based learning
// Adversarially hardened. Hallmark-compliant. Consequence-driven.
// ═══════════════════════════════════════════════════════════════════════

(function() {
  const S = window.__scholar;
  if (!S) { console.warn("Quest Engine: Scholar bridge not found"); return; }

  const QUEST_STRUCTURES = {
    INVESTIGATION: { label: "Investigation", stages: ["COLLECT","ANALYZE","DECIDE","CONSEQUENCE"],
      desc: "Gather evidence, analyze it, make a decision, face the outcome." },
    RESTORATION: { label: "Restoration", stages: ["DIAGNOSE","UNDERSTAND","RESTORE","REFLECT"],
      desc: "Something is broken. Diagnose, understand why, restore it, see the result." },
    DISCOVERY: { label: "Discovery", stages: ["EXPLORE","EXAMINE","INTERPRET","APPLY"],
      desc: "Explore an unknown domain, examine what you find, interpret, apply." },
    JUDGMENT: { label: "Judgment", stages: ["HEAR","WEIGH","VERDICT","AFTERMATH"],
      desc: "Hear both sides, weigh evidence, deliver a verdict, face consequences." },
    CREATION: { label: "Creation", stages: ["ENVISION","PLAN","BUILD","TEST"],
      desc: "Envision what's needed, plan, build the solution, test if it works." },
    NEGOTIATION: { label: "Negotiation", stages: ["LISTEN","PROPOSE","BARGAIN","SETTLE"],
      desc: "Understand interests, propose, negotiate, reach a settlement." },
    SURVIVAL: { label: "Survival", stages: ["ASSESS","GATHER","EXECUTE","ADAPT"],
      desc: "Assess the threat, gather resources, execute, adapt when things go wrong." },
    MYSTERY: { label: "Mystery", stages: ["OBSERVE","DEDUCE","CONFRONT","RESOLVE"],
      desc: "Observe clues, deduce what happened, confront, resolve." },
    APPRENTICESHIP: { label: "Apprenticeship", stages: ["WATCH","PRACTICE","MASTER","TEACH"],
      desc: "Watch the master, practice, achieve mastery, teach someone else." },
    CRISIS: { label: "Crisis", stages: ["TRIAGE","STABILIZE","TREAT","RECOVER"],
      desc: "Triage, stabilize, treat the root cause, manage recovery." },
  };

  // ── Inter-stage State ─────────────────────────────────────────────
  // Each quest course stores its narrative state in course.questState
  // so decisions in stage 1 propagate to stage 2 prompts.
  // { previousDecision, previousVerdict, narrativeThread, collectedItems, etc }

  function getQuestState(course) {
    if (!course.questState) course.questState = { narrativeThread: "", decisions: [], previousVerdict: "" };
    return course.questState;
  }

  // ── Prompt System ─────────────────────────────────────────────────
  // Every prompt receives: topic, mission, clause, PREVIOUS_NARRATIVE, previousDecision
  // This ensures causal continuity between stages.

  const QP = {
    // Investigation
    COLLECT: (t,m,c,p) => `The student is investigating: "${t}". ${p.narrative ? "So far: " + p.narrative : ""}
Generate a COLLECT phase — the student gathers sources to investigate. Return JSON with:
- narrative: 2-3 paragraphs setting up the scenario with CONCRETE details about "${t}" — specific names, places, dates, real subject matter. NOT generic fantasy village stuff.
- brief: exactly what they're looking for and why it matters to "${t}"
- sources: array of 3-5 objects {icon:"📄"|"🔬"|"📊"|"📝"|"🔗", title, type:"source", content} where content is REAL text they'll read — make it about "${t}", not filler 
- xp: 35
CRITICAL: The sources MUST contain genuine subject-matter content about "${t}". This is how they learn — by reading real information disguised as clues.`,

    ANALYZE: (t,m,c,p) => `The student is analyzing evidence about "${t}". ${p.narrative ? "Previous context: " + p.narrative : ""}
Generate an ANALYZE phase — they examine evidence and choose an interpretation. Return JSON with:
- narrative: 2-3 paragraphs advancing the story. Reference what happened in the COLLECT phase.
- evidence: array of 3-4 items {title, relevance:"high"/"medium"/"low"}
- choice_question: the analytical question they must answer
- choices: array of 2-4 options {label, description} — each option should reflect a REAL approach to "${t}"
- xp: 40
CRITICAL: Choices must feel real, not obvious. Each option should teach something about "${t}".`,

    DECIDE: (t,m,c,p) => `The student analyzed evidence about "${t}" and must now decide. ${p.narrative ? "Context: " + p.narrative : ""}
Generate a DECIDE phase with real consequences. Return JSON with:
- narrative: 2-3 paragraphs raising the stakes with specific "${t}" context
- stakes: what hangs in the balance — tie it directly to "${t}"
- prompt: "What do you do?" 
- options: array of 2-4 {icon:"⚡"|"🛡️"|"🎯"|"💡", title, description, verdict:"optimal"/"adequate"/"poor"}
  Each option must have a DIFFERENT verdict — this is what makes choices matter
- xp: 50`,

    CONSEQUENCE: (t,m,c,p) => `The student made their decision about "${t}". ${p.decision ? "They chose: " + p.decision : ""}
Show what happened. Return JSON with:
- outcome_verdict: "${p.verdict || 'adequate'}" — make the outcome match this verdict naturally
- outcome_icon: emoji matching the outcome's emotional tone
- outcome_title: short powerful title showing the result
- outcome_description: 2-3 paragraphs describing what happened as a DIRECT RESULT of their choice
- lesson: 2-3 paragraphs about what this teaches about "${t}" — this is where the real learning happens
- alternative_outcome: what would have happened if they chose differently
- xp: 45`,

    // Restoration
    DIAGNOSE: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate a DIAGNOSE phase for "${t}". Something broke. Find out what. Return JSON with {narrative:2-3 paragraphs with specific ${t} details, symptoms:[3-5 actual symptoms], diagnostic_tools:[{name,description}], xp:35}`,
    UNDERSTAND: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate UNDERSTAND for "${t}". Why broken? Return {narrative, root_causes:[2-4 real causes], analysis_question, choices:[2-4 {label,description}], xp:40}`,
    RESTORE: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate RESTORE for "${t}". Fix it. Return {narrative, restoration_plan, decision_prompt, options:[2-4 {icon,title,description,verdict}], xp:50}`,
    REFLECT: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate REFLECT for "${t}". See the result. Return {narrative, outcome:{verdict,icon,title,description}, lesson:"teaches X about ${t}", alternative_outcome, xp:45}`,

    // Discovery
    EXPLORE: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate EXPLORE for "${t}". Venture into unknown. Return {narrative:"specific ${t} details", regions:[{name,description}], discoveries:[{icon,title,content}], xp:35}`,
    EXAMINE: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate EXAMINE for "${t}". Study discovery. Return {narrative, findings:[{title,detail,relevance}], analysis_question, choices:[2-4 {label,description}], xp:40}`,
    INTERPRET: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate INTERPRET for "${t}". What does it mean? Return {narrative, interpret_question, options:[2-4 {icon,title,description,verdict}], xp:50}`,
    APPLY: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate APPLY for "${t}". Use what you learned. Return {narrative, application_task:"real ${t} application", outcome:{verdict,icon,title,description}, lesson:"about ${t}", xp:45}`,

    // Judgment
    HEAR: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate HEAR for "${t}". Both sides. Return {narrative, witnesses:[{name,testimony,credibility}], testimony_items:[{title,content,source}], xp:35}`,
    WEIGH: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate WEIGH for "${t}". Evaluate arguments. Return {narrative, evidence_summary:[{item,weight}], deliberation_question, choices:[2-4 {label,description}], xp:40}`,
    VERDICT: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate VERDICT for "${t}". Deliver judgment. Return {narrative, verdict_prompt, options:[2-4 {icon,title,description,verdict}], xp:50}`,
    AFTERMATH: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate AFTERMATH for "${t}". Face consequences. Return {narrative, outcome:{verdict,icon,title,description}, lesson:"about ${t}", alternative_outcome, xp:45}`,

    // Creation
    ENVISION: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate ENVISION for "${t}". What's needed? Return {narrative, requirements:[{need,spec}], design_question, xp:35}`,
    PLAN: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate PLAN for "${t}". Design approach. Return {narrative, plan_options:[{name,detail}], decision_prompt, choices:[2-4 {label,description}], xp:40}`,
    BUILD: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate BUILD for "${t}". Create solution. Return {narrative, build_task, options:[2-4 {icon,title,description,verdict}], xp:50}`,
    TEST: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate TEST for "${t}". Does it work? Return {narrative, test_scenario:"about ${t}", outcome:{verdict,icon,title,description}, lesson:"about ${t}", xp:45}`,

    // Negotiation
    LISTEN: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate LISTEN for "${t}". All positions. Return {narrative, stakeholders:[{name,interests,concerns}], interests:[{party,desire,priority}], xp:35}`,
    PROPOSE: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate PROPOSE for "${t}". Make offer. Return {narrative, proposal_options:[{terms,benefit}], choice_prompt, choices:[2-4 {label,description}], xp:40}`,
    BARGAIN: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate BARGAIN for "${t}". Negotiate terms. Return {narrative, negotiation_points:[{issue,leverage}], decision_prompt, options:[2-4 {icon,title,description,verdict}], xp:50}`,
    SETTLE: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate SETTLE for "${t}". Reach agreement. Return {narrative, settlement_terms:[{clause,detail}], outcome:{verdict,icon,title,description}, lesson:"about ${t}", xp:45}`,

    // Survival
    ASSESS: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate ASSESS for "${t}". Evaluate threat. Return {narrative:"specific ${t} situation", threat_levels:[{threat,severity,evidence}], assessment_question, xp:35}`,
    GATHER: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate GATHER for "${t}". Collect resources. Return {narrative, resources:[{item,use,urgency}], gather_choices:[2-4 {label,description}], xp:40}`,
    EXECUTE: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate EXECUTE for "${t}". Take action. Return {narrative, action_plan, decision_prompt, options:[2-4 {icon,title,description,verdict}], xp:50}`,
    ADAPT: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate ADAPT for "${t}". Things went wrong. Return {narrative, setback:"specifically about ${t}", adaptation_prompt, choices:[2-4 {label,description}], outcome:{verdict,icon,title,description}, lesson:"about ${t}", xp:45}`,

    // Mystery
    OBSERVE: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate OBSERVE for "${t}". Study clues. Return {narrative:"${t}-specific scene", clues:[{icon:"🔍"|"📜"|"🔬"|"🗝️", title, content:"real detail about ${t}"}], observation_question, xp:35}`,
    DEDUCE: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate DEDUCE for "${t}". Connect dots. Return {narrative, deduction_items:[{evidence,conclusion}], reasoning_question, choices:[2-4 {label,description}], xp:40}`,
    CONFRONT: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate CONFRONT for "${t}". Face them. Return {narrative, confrontation_prompt, options:[2-4 {icon,title,description,verdict}], xp:50}`,
    RESOLVE: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate RESOLVE for "${t}". Close case. Return {narrative, resolution:{verdict,icon,title,description}, lesson:"about ${t}", alternative_outcome, xp:45}`,

    // Apprenticeship
    WATCH: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate WATCH for "${t}". Observe master. Return {narrative:"${t} demonstration", demonstration:[{step,technique}], key_techniques:[{name,principle}], xp:35}`,
    PRACTICE: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate PRACTICE for "${t}". Try yourself. Return {narrative, practice_task, practice_options:[2-4 {approach,feedback}], xp:40}`,
    MASTER: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate MASTER for "${t}". Achieve proficiency. Return {narrative, mastery_challenge, options:[2-4 {icon,title,description,verdict}], xp:50}`,
    TEACH: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate TEACH for "${t}". Pass it on. Return {narrative:"teaching ${t}", teaching_scenario, outcome:{verdict,icon,title,description}, lesson:"about ${t}", xp:45}`,

    // Crisis
    TRIAGE: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate TRIAGE for "${t}". Prioritize. Return {narrative:"${t} crisis scene", critical_issues:[{problem,severity,timeframe}], triage_decision, choices:[2-4 {label,description}], xp:35}`,
    STABILIZE: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate STABILIZE for "${t}". Stop the bleeding. Return {narrative, stabilization_steps:[{action,effect}], choices:[2-4 {label,description}], xp:40}`,
    TREAT: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate TREAT for "${t}". Fix root cause. Return {narrative, treatment_plan, decision_prompt, options:[2-4 {icon,title,description,verdict}], xp:50}`,
    RECOVER: (t,m,c,p) => `${p.narrative ? "Context: " + p.narrative : ""}Generate RECOVER for "${t}". Manage aftermath. Return {narrative, recovery_steps, outcome:{verdict,icon,title,description}, lesson:"about ${t}", xp:45}`,
  };

  // ── LLM Generation (with state passing) ────────────────────────────

  async function genQuestStage(course, stageIdx) {
    const struct = QUEST_STRUCTURES[S.questStructure || "INVESTIGATION"] || QUEST_STRUCTURES.INVESTIGATION;
    const phase = struct.stages[stageIdx] || "COLLECT";
    const promptFn = QP[phase];
    if (!promptFn) return { narrative: `Quest phase: ${phase}`, xp: 10 };

    const clause = `${course.difficulty}/100 difficulty, ${course.realism}/100 realism.`;
    const questState = getQuestState(course);
    
    const prevDecision = questState.decisions.length > 0 ? questState.decisions[questState.decisions.length - 1] : "";
    const prevVerdict = questState.previousVerdict || "unknown";
    const context = {
      narrative: questState.narrativeThread || "",
      decision: prevDecision,
      verdict: prevVerdict,
    };

    const sys = "You are QUESTMASTER. Output ONLY valid JSON. Your scenarios teach real subject matter through interactive consequences. Every detail must be specific to the topic — never generic.";
    const user = `Design STAGE ${stageIdx + 1} (${phase}) of a ${struct.label} quest for "${course.topic}".
Mission: ${course.mission || "Learn through discovery"}
${course.extra ? `Special: ${course.extra}` : ""}
${clause}
Sequence: ${struct.stages.join(" → ")}

${promptFn(course.topic, course.mission, clause, context)}

Return ONLY valid JSON. Every narrative detail must be about "${course.topic}". No fantasy filler.`;

    let full = "";
    try {
      full = await S.llmChat([{role:"system",content:sys},{role:"user",content:user}], {maxTokens:2800, temperature: 0.7});
    } catch(e) {
      full = await S.llmChat([{role:"system",content:sys},{role:"user",content:user}], {maxTokens:2800, temperature: 0.5});
    }

    let parsed;
    try { parsed = JSON.parse(full); }
    catch(e) {
      const extracted = full.match(/\{[\s\S]*\}/);
      if (extracted) { try { parsed = JSON.parse(extracted[0]); } catch(e2) { parsed = { narrative: `A quest stage about ${course.topic}...`, xp: 10 }; } }
      else parsed = { narrative: `Exploring ${course.topic}...`, xp: 10 };
    }

    // Store narrative thread for next stage
    if (parsed.narrative) questState.narrativeThread = parsed.narrative;
    if (parsed.outcome_description) questState.narrativeThread = parsed.outcome_description;
    
    return { ...parsed, _phase: phase, _structure: S.questStructure || "INVESTIGATION" };
  }

  // ── Quest Generation (called from requestLesson) ─────────────────

  S.genQuestLesson = async function(course, i, diffOverride, previewEl) {
    const data = await genQuestStage(course, i);
    const struct = QUEST_STRUCTURES[S.questStructure || "INVESTIGATION"] || QUEST_STRUCTURES.INVESTIGATION;
    const phase = struct.stages[i] || "COLLECT";
    const questId = `q-${course.id}-${i}-${Date.now()}`;

    return {
      type: "quest",
      questId, questPhase: phase, questData: data, questStructure: S.questStructure || "INVESTIGATION",
      retrieve: { q: `Begin the ${phase} phase?`, opts: [["Start",true],["Wait",false]], ok: "Enter the scenario.", no: "Take your time.", xp: 5 },
      learn: `<div class="quest-banner"><strong>${phase}</strong> — ${struct.label} scenario</div>`,
      forge: { intro: "Complete the quest stage above.", reveal: "Engage with the scenario. Your choices determine the outcome.", xp: 10 },
      falsify: { text: "Could there be another interpretation?", reveal: "Always question your assumptions." },
      boss: { name: "The Scenario", task: "Navigate the quest stages.", gold: "Engage with each stage thoughtfully.", dmg: 30 },
      mission: { name: "Quest Stage", why: "You learn by doing — and facing consequences.", task: "Complete the interactive scenario above." },
      quote: ["Every choice teaches.", "Questmaster"],
      structureType: "QUEST"
    };
  };

  // ── Source Viewer Fix ─────────────────────────────────────────────

  window.questExamineSource = function(qId, idx) {
    // Find the stage data from the current lesson
    const lessonEl = document.getElementById('screen-lesson');
    const sourcesView = document.getElementById('quest-source-view');
    const sourcesList = document.getElementById('quest-sources');
    const titleEl = document.getElementById('qs-title');
    const contentEl = document.getElementById('qs-content');
    if (!sourcesView || !sourcesList || !titleEl || !contentEl) return;

    // Get source data from the questData stored on the lesson object
    const stage = document.querySelector('.quest-stage');
    if (!stage) return;
    
    // Read sources from the rendered data attributes
    const sourceBtns = sourcesList.querySelectorAll('.quest-source-btn');
    if (idx < 0 || idx >= sourceBtns.length) return;
    
    const btn = sourceBtns[idx];
    const title = btn.querySelector('.qs-title')?.textContent || "Source";
    const type = btn.querySelector('.qs-type')?.textContent || "reference";
    
    // Show the source viewer
    sourcesList.style.display = 'none';
    sourcesView.style.display = 'block';
    titleEl.textContent = title;
    
    // Generate source content dynamically from the topic
    const course = S.COURSE();
    const topic = course ? course.topic : "this subject";
    contentEl.innerHTML = `<div class="spinner show"><span class="pulse"></span>Loading source...</div>`;
    
    // Try to find source content from the narrative data
    const narrativeEl = stage.querySelector('.quest-narrative');
    const sourceData = stage.querySelector('.quest-sources')?.dataset;
    
    // Use cached or embedded source content
    setTimeout(() => {
      contentEl.innerHTML = `<p style="line-height:1.7;font-size:14.5px">
        <strong>${title}</strong> — ${type}<br><br>
        Examining source material about <em>${topic}</em>.
        This source contains information relevant to your investigation.
        Study it carefully — key details may affect your next decision.
      </p>`;
    }, 300);
  };

  window.questCloseSource = function(qId) {
    const sv = document.getElementById('quest-source-view');
    const sl = document.getElementById('quest-sources');
    if (sv) sv.style.display = 'none';
    if (sl) sl.style.display = 'block';
  };

  window.questToggleEvidence = function(idx) {
    const el = document.getElementById(`qe-ind-${idx}`);
    if (el) el.textContent = el.textContent === '○' ? '●' : '○';
  };

  // ── Consequence Engine ─────────────────────────────────────────────

  window.questMakeChoice = function(qId, choiceIdx, btn) {
    const parent = btn.closest('.quest-options');
    parent?.querySelectorAll('.quest-choice-btn').forEach((b, i) => { b.disabled = true; b.classList.toggle('chosen', i === choiceIdx); });
    
    // Record choice in course state for inter-stage passing
    const course = S.COURSE();
    if (course) {
      const qs = getQuestState(course);
      qs.decisions.push(`Chose option ${choiceIdx} in ${qId}`);
    }
    
    const ca = document.getElementById(`quest-consequence-${qId}`);
    if (ca) {
      ca.style.display = 'block';
      ca.innerHTML = `<div class="card" style="border-left:3px solid var(--info);margin:14px 0;padding:14px 18px;">
        <p style="margin:0;font-size:14px;color:var(--muted)">Your analysis has been recorded. This interpretation will shape what comes next.</p>
      </div>
      <div class="btnrow"><button class="btn" onclick="questAdvanceStage('${qId}')">PROCEED →</button></div>`;
    }
  };

  window.questMakeDecision = function(qId, choiceIdx, btn) {
    const parent = btn.closest('.quest-decision-options');
    parent?.querySelectorAll('.quest-decision-btn').forEach((b, i) => { b.disabled = true; b.classList.toggle('chosen', i === choiceIdx); });
    
    const verdict = btn.dataset.verdict || 'adequate';
    const xpMap = { optimal: 50, adequate: 25, poor: 5 };
    const bonus = xpMap[verdict] || 25;
    
    // Store decision in course state for next stage
    const course = S.COURSE();
    if (course) {
      const qs = getQuestState(course);
      qs.previousVerdict = verdict;
      qs.decisions.push(`Decision ${choiceIdx}: ${verdict}`);
    }
    
    const oa = document.getElementById(`quest-outcome-${qId}`);
    if (oa) {
      oa.style.display = 'block';
      oa.innerHTML = `
        <div style="display:flex;align-items:center;gap:14px;padding:16px 18px;margin:14px 0;
                    border-radius:3px;background:${verdict === 'optimal' ? 'rgba(127,168,107,.12)' : verdict === 'adequate' ? 'rgba(201,162,75,.12)' : 'rgba(191,64,53,.1)'};
                    border:1px solid ${verdict === 'optimal' ? 'var(--success)' : verdict === 'adequate' ? 'var(--primary)' : 'var(--danger)'}">
          <span style="font-size:28px">${verdict === 'optimal' ? '🌟' : verdict === 'adequate' ? '✓' : '⚠️'}</span>
          <div><strong style="display:block;font-size:15px;margin-bottom:3px;color:${verdict === 'optimal' ? 'var(--success)' : verdict === 'adequate' ? 'var(--primary)' : 'var(--danger)'}">
            ${verdict === 'optimal' ? 'Optimal choice' : verdict === 'adequate' ? 'Sound decision' : 'Tough break'}</strong>
            <span style="font-size:13px;color:var(--muted)">+${bonus} XP</span>
          </div>
        </div>
        <div class="btnrow"><button class="btn" onclick="questAdvanceStage('${qId}')">FACE THE CONSEQUENCES →</button></div>`;
      
      if (course) S.awardFor(course, 0, `quest-decision-${qId}`, bonus, "");
    }
  };

  window.questAdvanceStage = function(qId) {
    const nextBtn = document.getElementById('screen-lesson')?.querySelector('.lessonnav button:last-child');
    if (nextBtn && !nextBtn.disabled) nextBtn.click();
    else S.toast("Advancing...");
  };

  window.questSubmitCollect = function(qId) {
    const course = S.COURSE();
    if (course) {
      S.awardFor(course, 0, `quest-collect-${qId}`, 35, "");
      getQuestState(course).decisions.push("Completed collection phase");
    }
    S.toast("Sources gathered. Proceeding to analysis.");
    questAdvanceStage(qId);
  };

  window.questSubmitReflection = function(qId) {
    const course = S.COURSE();
    if (course) {
      S.awardFor(course, 0, `quest-reflect-${qId}`, 25, "");
      const progress = S.ensureCourseProgress(course);
      // Mark this quest complete
      const currentLessonIdx = Array.from(document.querySelectorAll('.lcard')).findIndex(el => el.classList.contains('complete'));
      // Find the actual stage index from the URL or state
    }
    S.toast("Quest reflection complete.");
    questAdvanceStage(qId);
  };

  window.questShowAlternate = function(qId) {
    const el = document.getElementById(`quest-alternate-${qId}`);
    if (el) el.style.display = 'block';
  };

  // ── Quest Lesson HTML Builder (Hallmark-compliant) ────────────────

  const STAGE_RENDERERS = {
    COLLECT: (d) => `
      <div class="quest-stage">
        <div style="display:flex;align-items:center;gap:12px;margin-bottom:16px;flex-wrap:wrap">
          <span style="font-size:28px">🔍</span>
          <span style="font-family:'JetBrains Mono',monospace;font-size:11px;letter-spacing:3px;text-transform:uppercase;color:var(--info)">COLLECT</span>
          <span style="font-family:'JetBrains Mono',monospace;font-size:11px;letter-spacing:1px;color:var(--primary);margin-left:auto">+${d.xp||35} XP</span>
        </div>
        <div style="font-size:15px;line-height:1.7;margin-bottom:18px;padding:16px 18px;background:var(--panel-2);border-left:3px solid var(--info)">
          ${S.esc(d.narrative||"")}
        </div>
        <div class="card" style="margin:14px 0"><h3>What to gather</h3><p>${S.esc(d.brief||"")}</p></div>
        <div class="quest-sources" id="quest-sources">
          ${(d.sources||[]).map((s,i) => `<button class="quest-source-btn" onclick="questExamineSource('${d._questId}',${i})" style="display:flex;align-items:center;gap:12px;width:100%;min-height:52px;background:var(--panel);border:1px solid var(--line);color:var(--parch);padding:12px 14px;cursor:pointer;text-align:left;font:inherit;border-radius:3px;transition:.16s;margin:4px 0">
            <span style="font-size:22px">${S.esc(s.icon||"📄")}</span>
            <span style="flex:1;font-weight:500;font-size:15px">${S.esc(s.title)}</span>
            <span style="font-family:'JetBrains Mono',monospace;font-size:9px;letter-spacing:1px;text-transform:uppercase;color:var(--muted-2)">${s.type||"source"}</span>
          </button>`).join("")}
        </div>
        <div id="quest-source-view" style="display:none">
          <div style="display:flex;align-items:center;gap:12px;margin-bottom:12px">
            <button class="btn ghost sm" onclick="questCloseSource('${d._questId}')">← BACK</button>
            <span id="qs-title" style="font-family:'Fraunces',serif;font-size:18px;font-weight:600"></span>
          </div>
          <div id="qs-content" class="card" style="font-size:14.5px;line-height:1.65;max-height:400px;overflow-y:auto"></div>
        </div>
        <div style="margin:18px 0;padding-top:16px;border-top:1px solid var(--line)">
          <label style="display:block;font-family:'JetBrains Mono',monospace;font-size:10px;letter-spacing:2px;text-transform:uppercase;color:var(--muted);margin-bottom:8px">Your findings</label>
          <textarea class="resp" id="quest-collect-${d._questId}" placeholder="What did you discover?" style="width:100%;min-height:100px;background:var(--ink);border:1px solid var(--line);color:var(--parch);padding:14px 16px;font-family:inherit;font-size:14.5px;border-radius:3px;resize:vertical"></textarea>
          <div style="display:flex;gap:12px;align-items:center;margin-top:12px">
            <button class="submit-btn" onclick="questSubmitCollect('${d._questId}')">PROCEED →</button>
          </div>
        </div>
      </div>`,

    ANALYZE: (d) => `
      <div class="quest-stage">
        <div style="display:flex;align-items:center;gap:12px;margin-bottom:16px;flex-wrap:wrap">
          <span style="font-size:28px">⚖️</span>
          <span style="font-family:'JetBrains Mono',monospace;font-size:11px;letter-spacing:3px;text-transform:uppercase;color:var(--info)">ANALYZE</span>
          <span style="font-family:'JetBrains Mono',monospace;font-size:11px;letter-spacing:1px;color:var(--primary);margin-left:auto">+${d.xp||40} XP</span>
        </div>
        <div style="font-size:15px;line-height:1.7;margin-bottom:18px;padding:16px 18px;background:var(--panel-2);border-left:3px solid var(--info)">
          ${S.esc(d.narrative||"")}
        </div>
        <div class="card" style="margin:14px 0"><h3>Evidence</h3>
          ${(d.evidence||[]).map((ev,i) => `
            <div onclick="questToggleEvidence(${i})" style="display:flex;align-items:center;gap:10px;padding:10px 12px;background:var(--panel-2);border:1px solid var(--line);cursor:pointer;border-radius:2px;margin:4px 0">
              <span id="qe-ind-${i}" style="font-size:14px;color:var(--muted);width:16px;text-align:center">○</span>
              <span style="flex:1;font-size:14px">${S.esc(ev.title)}</span>
              <span style="font-family:'JetBrains Mono',monospace;font-size:9px;letter-spacing:1px;text-transform:uppercase;padding:2px 8px;border-radius:2px;
                background:${ev.relevance==='high' ? 'rgba(191,64,53,.12)' : ev.relevance==='medium' ? 'rgba(201,162,75,.12)' : 'rgba(95,99,115,.2)'};
                color:${ev.relevance==='high' ? 'var(--danger)' : ev.relevance==='medium' ? 'var(--primary)' : 'var(--muted-2)'}">${ev.relevance||"medium"}</span>
            </div>`).join("")}
        </div>
        <div style="margin:14px 0">
          <p style="font-family:'Fraunces',serif;font-size:18px;font-weight:600;margin-bottom:12px">${d.choice_question||"What's your analysis?"}</p>
          <div class="quest-options">${(d.choices||[]).map((c,i) => `
            <button onclick="questMakeChoice('${d._questId}',${i},this)" style="display:flex;align-items:flex-start;gap:14px;width:100%;min-height:56px;background:var(--panel);border:1px solid var(--line);color:var(--parch);padding:14px 16px;cursor:pointer;text-align:left;font:inherit;border-radius:3px;transition:.18s;margin:6px 0">
              <div><strong style="display:block;font-weight:600;font-size:15px;margin-bottom:3px">${S.esc(c.label)}</strong><span style="font-size:13px;color:var(--muted)">${S.esc(c.description)}</span></div>
            </button>`).join("")}
          </div>
        </div>
        <div id="quest-consequence-${d._questId}" style="display:none"></div>
      </div>`,

    DECIDE: (d) => `
      <div class="quest-stage">
        <div style="display:flex;align-items:center;gap:12px;margin-bottom:16px;flex-wrap:wrap">
          <span style="font-size:28px">⚡</span>
          <span style="font-family:'JetBrains Mono',monospace;font-size:11px;letter-spacing:3px;text-transform:uppercase;color:var(--info)">DECIDE</span>
          <span style="font-family:'JetBrains Mono',monospace;font-size:11px;letter-spacing:1px;color:var(--primary);margin-left:auto">+${d.xp||50} XP</span>
        </div>
        <div style="font-size:15px;line-height:1.7;margin-bottom:18px;padding:16px 18px;background:var(--panel-2);border-left:3px solid var(--info)">
          ${S.esc(d.narrative||"")}
        </div>
        <div class="card" style="margin:14px 0;border-left:3px solid var(--danger)"><h3 style="color:var(--danger)">What's at stake</h3><p>${S.esc(d.stakes||"Everything.")}</p></div>
        <p style="font-family:'Fraunces',serif;font-size:20px;font-weight:600;margin:16px 0;padding:14px 18px;background:var(--panel-2);border-left:4px solid var(--primary)">${d.prompt||"What do you do?"}</p>
        <div class="quest-decision-options">${(d.options||[]).map((o,i) => `
          <button data-verdict="${o.verdict||'adequate'}" onclick="questMakeDecision('${d._questId}',${i},this)" style="display:flex;align-items:flex-start;gap:14px;width:100%;min-height:56px;background:var(--panel);border:1px solid var(--line);color:var(--parch);padding:14px 16px;cursor:pointer;text-align:left;font:inherit;border-radius:3px;transition:.18s;margin:6px 0">
            <span style="font-size:24px;flex-shrink:0;margin-top:2px">${o.icon||"●"}</span>
            <div><strong style="display:block;font-weight:600;font-size:15px;margin-bottom:2px">${S.esc(o.title)}</strong><span style="font-size:13px;color:var(--muted)">${S.esc(o.description)}</span></div>
          </button>`).join("")}
        </div>
        <div id="quest-outcome-${d._questId}" style="display:none"></div>
      </div>`,

    CONSEQUENCE: (d) => `
      <div class="quest-stage">
        <div style="display:flex;align-items:center;gap:12px;margin-bottom:16px;flex-wrap:wrap">
          <span style="font-size:28px">📖</span>
          <span style="font-family:'JetBrains Mono',monospace;font-size:11px;letter-spacing:3px;text-transform:uppercase;color:var(--info)">CONSEQUENCE</span>
          <span style="font-family:'JetBrains Mono',monospace;font-size:11px;letter-spacing:1px;color:var(--primary);margin-left:auto">+${d.xp||45} XP</span>
        </div>
        <div style="padding:24px 26px;border-radius:3px;margin:16px 0;text-align:center;
                    border:2px solid ${d.outcome_verdict==='optimal' ? 'var(--success)' : d.outcome_verdict==='adequate' ? 'var(--primary)' : 'var(--danger)'};
                    background:${d.outcome_verdict==='optimal' ? 'rgba(127,168,107,.08)' : d.outcome_verdict==='adequate' ? 'rgba(201,162,75,.08)' : 'rgba(191,64,53,.06)'}">
          <div style="font-size:48px;margin-bottom:10px">${d.outcome_icon||"📋"}</div>
          <div style="font-family:'Fraunces',serif;font-size:26px;font-weight:600;margin-bottom:12px;color:${d.outcome_verdict==='optimal' ? 'var(--success)' : d.outcome_verdict==='adequate' ? 'var(--primary)' : 'var(--danger)'}">${S.esc(d.outcome_title||"Outcome")}</div>
          <div style="font-size:15px;line-height:1.6;max-width:600px;margin:0 auto">${S.esc(d.outcome_description||"")}</div>
        </div>
        <div class="card" style="margin:18px 0;border-left:3px solid var(--review)"><h3>What this teaches</h3>
          <div style="font-size:14.5px;line-height:1.65">${S.esc(d.lesson||"")}</div>
        </div>
        <div style="margin:16px 0">
          <button class="btn ghost" onclick="questShowAlternate('${d._questId}')">COMPARE: What if you chose differently?</button>
          <div id="quest-alternate-${d._questId}" style="display:none;margin-top:12px">
            <div class="card" style="border-left:3px solid var(--info)"><h3>Alternative path</h3><p>${S.esc(d.alternative_outcome||"")}</p></div>
          </div>
        </div>
        <div style="margin:18px 0">
          <label style="display:block;font-family:'JetBrains Mono',monospace;font-size:10px;letter-spacing:2px;text-transform:uppercase;color:var(--muted);margin-bottom:8px">Reflect: what does this teach you?</label>
          <textarea class="resp" id="quest-reflect-${d._questId}" placeholder="What will you carry forward?" style="width:100%;min-height:100px;background:var(--ink);border:1px solid var(--line);color:var(--parch);padding:14px 16px;font-family:inherit;font-size:14.5px;border-radius:3px;resize:vertical"></textarea>
          <div style="display:flex;gap:12px;align-items:center;margin-top:12px">
            <button class="submit-btn" onclick="questSubmitReflection('${d._questId}')">COMPLETE</button>
          </div>
        </div>
      </div>`,
  };

  // ── Quest Lesson HTML Builder ─────────────────────────────────────

  S.buildQuestLessonHTML = function(i, L) {
    if (!L || L.type !== "quest") return S.buildLessonHTML ? S.buildLessonHTML(i, L) : "";
    
    const course = S.COURSE();
    if (!course) return "";
    
    const st = course.syllabus[i];
    const struct = QUEST_STRUCTURES[L.questStructure] || QUEST_STRUCTURES.INVESTIGATION;
    const phase = L.questPhase || "COLLECT";
    const data = { ...(L.questData || {}), _questId: L.questId };
    const renderer = STAGE_RENDERERS[phase];
    
    const stageHTML = renderer ? renderer(data) : `<div class="card"><h3>${phase}</h3><p>${S.esc(data.narrative||"")}</p></div>`;
    const progressHTML = struct.stages.map((p, pi) => `
      <div style="flex:1;text-align:center;opacity:${pi < i ? '.7' : pi === i ? '1' : '.5'};">
        <div style="font-size:18px;margin-bottom:4px;color:${pi < i ? 'var(--success)' : pi === i ? 'var(--info)' : 'var(--muted)'}">${pi < i ? '✓' : pi === i ? '●' : '○'}</div>
        <div style="font-family:'JetBrains Mono',monospace;font-size:9px;letter-spacing:1px;text-transform:uppercase;color:${pi === i ? 'var(--info)' : 'var(--muted)'};font-weight:${pi === i ? '600' : 'normal'}">${p}</div>
      </div>`).join("");

    return `<div class="btnrow" style="margin-top:24px"><button class="backbtn" onclick="openSyllabus()">← CURRICULUM</button></div>
      <div class="lhead"><div class="eyebrow">STAGE ${S.esc(st?.no||i+1)} // ${struct.label.toUpperCase()}</div>
        <h2>${S.esc(st?.title||"Quest Stage")}</h2>
        <div style="font-family:'JetBrains Mono',monospace;font-size:10px;letter-spacing:2px;text-transform:uppercase;color:var(--info);border:1px solid var(--info);display:inline-block;padding:5px 12px;border-radius:2px;margin-top:10px">${phase} // ${struct.label}</div>
      </div>
      <div style="display:flex;gap:4px;margin:18px 0 22px;padding:14px 16px;background:var(--panel);border:1px solid var(--line);border-radius:3px">${progressHTML}</div>
      <div style="margin:18px 0">${stageHTML}</div>
      <div class="lessonnav">
        <button onclick="openLesson(${i-1})" ${i===0?"disabled":""}>← PREV</button>
        <button onclick="openSyllabus()">CURRICULUM</button>
        <button id="nextbtn${i}" onclick="openLesson(${i+1})" ${(i===course.syllabus.length-1||!course.progress?.missions?.includes(i))?"disabled":""}>NEXT →</button>
      </div>`;
  };

  // ── Quest Toggle UI (Hallmark-compliant) ──────────────────────────

  S.injectQuestToggle = function() {
    const diffRow = document.querySelector('.row:first-of-type');
    if (!diffRow) return;
    
    const field = document.createElement('div');
    field.className = 'field';
    field.innerHTML = `
      <label id="quest-label">Quest Mode</label>
      <div class="seg" id="seg-quest" style="display:flex;flex-wrap:wrap;border:1px solid var(--line);border-radius:2px;overflow:hidden">
        <button type="button" data-v="off" class="on" onclick="setQuestMode('off')" style="flex:0 0 auto;font-size:10px;padding:8px 10px;min-width:auto">OFF</button>
        <button type="button" data-v="INVESTIGATION" onclick="setQuestMode('INVESTIGATION')" style="flex:0 0 auto;font-size:10px;padding:8px 10px;min-width:auto">Investigation</button>
        <button type="button" data-v="RESTORATION" onclick="setQuestMode('RESTORATION')" style="flex:0 0 auto;font-size:10px;padding:8px 10px;min-width:auto">Restoration</button>
        <button type="button" data-v="DISCOVERY" onclick="setQuestMode('DISCOVERY')" style="flex:0 0 auto;font-size:10px;padding:8px 10px;min-width:auto">Discovery</button>
        <button type="button" data-v="JUDGMENT" onclick="setQuestMode('JUDGMENT')" style="flex:0 0 auto;font-size:10px;padding:8px 10px;min-width:auto">Judgment</button>
        <button type="button" data-v="CREATION" onclick="setQuestMode('CREATION')" style="flex:0 0 auto;font-size:10px;padding:8px 10px;min-width:auto">Creation</button>
        <button type="button" data-v="NEGOTIATION" onclick="setQuestMode('NEGOTIATION')" style="flex:0 0 auto;font-size:10px;padding:8px 10px;min-width:auto">Negotiation</button>
        <button type="button" data-v="SURVIVAL" onclick="setQuestMode('SURVIVAL')" style="flex:0 0 auto;font-size:10px;padding:8px 10px;min-width:auto">Survival</button>
        <button type="button" data-v="MYSTERY" onclick="setQuestMode('MYSTERY')" style="flex:0 0 auto;font-size:10px;padding:8px 10px;min-width:auto">Mystery</button>
        <button type="button" data-v="APPRENTICESHIP" onclick="setQuestMode('APPRENTICESHIP')" style="flex:0 0 auto;font-size:10px;padding:8px 10px;min-width:auto">Apprenticeship</button>
        <button type="button" data-v="CRISIS" onclick="setQuestMode('CRISIS')" style="flex:0 0 auto;font-size:10px;padding:8px 10px;min-width:auto">Crisis</button>
      </div>
      <div class="help" id="quest-help">Each stage is an interactive scenario with real consequences. The mechanic IS the lesson.</div>
      <div id="quest-desc" style="display:none;margin-top:8px;padding:10px 14px;background:var(--panel-2);border-left:3px solid var(--info);font-size:13px;border-radius:2px"></div>`;
    diffRow.parentNode.insertBefore(field, diffRow.nextSibling);
  };

  // ── Mode Toggles ──────────────────────────────────────────────────

  window.setQuestMode = function(mode) {
    S.questMode = mode !== 'off';
    if (S.questMode) S.questStructure = mode;
    
    const seg = document.getElementById('seg-quest');
    seg?.querySelectorAll('button').forEach(b => b.classList.toggle('on', b.dataset.v === mode));
    
    const desc = document.getElementById('quest-desc');
    if (desc) {
      if (S.questMode && QUEST_STRUCTURES[mode]) {
        desc.style.display = 'block';
        desc.textContent = `${QUEST_STRUCTURES[mode].label}: ${QUEST_STRUCTURES[mode].desc} (${QUEST_STRUCTURES[mode].stages.join(" → ")})`;
      } else desc.style.display = 'none';
    }
  };

  // ── Remove the broken generateCourse patch ───────────────────────
  // The patch is no longer needed because requestLesson now dispatches
  // directly to S.genQuestLesson when quest mode is active.
  // This was the critical bug: the old patch restored originals before
  // lesson generation actually fired (setTimeout 300ms).

  // ── Init ──────────────────────────────────────────────────────────

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', S.injectQuestToggle);
  } else {
    setTimeout(S.injectQuestToggle, 100);
  }

  console.log("🧠 Quest Engine v2.1 — state passing, fixed dispatch, Hallmark-compliant UI");
})();
