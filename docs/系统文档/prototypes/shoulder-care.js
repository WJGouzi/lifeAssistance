const shoulderCare = (() => {
  const page='page-shoulder-care';
  const title='肩颈保健';
  let view='home';
  let coach, planKey, locked, reminderTimes;
  let roleSettingsParent='page-sys-settings';
  let unlocked=false, reminderPermission=true, mediaFailure=false;
  let cancelHold=()=>{}, releaseChapter=()=>{};
  let workout, dialogId, dialogOrigin, wasPaused=false;
  let generation=0, pcPhase, pcSession, pcGeneration=0;

  const actionIcons={
    '模拟设备解锁':'unlock','添加提醒时间':'plus','查看停止和就医提示':'alert','返回训练首页':'back',
    '使用这个计划':'check'
  };
  const content=()=>byId('shoulder-content');
  const footer=()=>byId('shoulder-footer');
  const voiceProfile=id=>shoulderPacks.find(pack=>pack.id===id)?.coach;
  const trainingProfile=()=>coach;
  const trainingVoiceId=()=>'shoulder-'+coach;
  const currentVoice=()=>shoulderCoaches[coach].name;
  const chosenPlan=()=>shoulderTrainingPlans[planKey];
  const planDurationMinutes=plan=>Math.max(1,Math.round(buildShoulderTimeline(plan,coach).reduce((sum,phase)=>sum+phase.seconds,0)/60));
  const lessonDosageText=lesson=>{
    const sets=lesson.sets??shoulderTiming.sets;
    const reps=lesson.reps??shoulderTiming.reps;
    return sets+' 组 × '+(lesson.bilateral?'左右各 '+(reps/2)+' 次':reps+' 次');
  };
  const active=()=>Boolean(workout);
  const notificationText = () => reminderPermission?'到点提醒「到你设置的活动时间了」。'
    :'系统通知权限未开启。允许通知后会按设置的时间提醒。';
  const openChapterSource = ([label,url]) => {
    const a = node('a','','sc-icon-button');
    a.href = url;
    a.target = '_blank';
    a.rel = 'noopener noreferrer';
    shoulderLabelControl(a,label);
    a.append(shoulderGlyph('link'));
    const row=node('div','','sc-action-row');
    row.append(node('span',label,'sc-action-label'),a);
    shoulderCell(row,a);
    return row;
  };


  function syncSystemRoleSummary() {
    const info=shoulderCoaches[coach];
    const avatar=byId('sys-role-avatar');
    const name=byId('sys-role-name');
    const intro=byId('sys-role-intro');
    if (avatar && shoulderMotionAssets[coach]) avatar.src=shoulderMotionAssets[coach].front;
    if (name && info) name.textContent=info.name+' · '+info.style;
    if (intro && info) intro.textContent='「'+info.greeting+'」';
  }

  function init() {
    coach=restore('system-role',restore('shoulder-coach','lin'));
    if (!shoulderCoaches[coach]) coach='lin';
    planKey=restore('shoulder-training-plan','neck');
    if (!Object.hasOwn(shoulderTrainingPlans,planKey)) planKey='neck';
    locked=restore('shoulder-lock',false);
    reminderTimes=readShoulderReminders();
    syncSystemRoleSummary();
    byId('shoulder-lock-badge').hidden=!locked;
    byId('shoulder-back').append(shoulderGlyph('back'));
    byId('shoulder-plans-btn')?.append(shoulderGlyph('plans'));
    byId('shoulder-book').append(shoulderGlyph('book'));
    byId('shoulder-settings').append(shoulderGlyph('settings'));
    byId('shoulder-refs')?.append(shoulderGlyph('link'));
    byId('shoulder-role-close')?.append(shoulderGlyph('cross'));
    byId('shoulder-refs-close')?.append(shoulderGlyph('cross'));
    const lockControl=byId('shoulder-lock-setting');
    lockControl.setAttribute('aria-pressed',String(locked));
    lockControl.textContent='肩颈保健隐私锁 · '+(locked?'已开启':'已关闭');
    show('home');
    document.addEventListener('visibilitychange',()=>{
      if (!document.hidden||currentPageId!==page) return;
      cancelHold();
      closeDialog(false,false);
      closeRoleModal(false);
      if (byId('modal-voice-picker').classList.contains('show')) closeVoicePickerModal();
      if (byId('modal-reminder-picker').classList.contains('show')) closeReminderPicker();
      if (active()) pause();
      else stopSound();
    });
  }

  function show(name,heading=title,returnTo=back) {
    cancelHold();
    cancelHold=()=>{};
    releaseChapter();
    releaseChapter=()=>{};
    stopSound();
    view=name;
    content().replaceChildren();
    delete content().dataset.phase;
    delete content().dataset.exercise;
    content().classList.remove('sc-workout-paused');
    footer().replaceChildren();
    footer().hidden=true;
    if (byId('shoulder-plans-btn')) {
      byId('shoulder-plans-btn').hidden=name!=='home';
      byId('shoulder-plans-btn').onclick=()=>plans();
    }
    byId('shoulder-book').hidden=name!=='home';
    byId('shoulder-settings').hidden=name!=='home';
    if (byId('shoulder-refs')) byId('shoulder-refs').hidden=true;
    if (byId('shoulder-repeat-pill')) byId('shoulder-repeat-pill').hidden=name!=='reminders';
    byId('shoulder-back').hidden=name==='training';
    byId('shoulder-book').onclick=()=>handbook(home);
    byId('shoulder-settings').onclick=()=>settings(home);
    byId('shoulder-title').textContent=heading;
    byId('shoulder-back').onclick=returnTo;
    byId(page).dataset.view=name;
    byId(page).scrollTop=0;
  }

  function formTitle(text, help='') {
    const heading = node('h2',text,'sc-heading');
    content().append(heading);
    if (help) content().append(node('p',help,'sc-help'));
  }
  function card(...children) {
    const container=node('div','','card sc-card');
    container.append(...children);
    content().append(container);
    return container;
  }
  function standalone(label,icon,callback,secondary=false) {
    const item=node('div','','sc-standalone');
    const control=shoulderIcon(label,icon,callback);
    control.classList.toggle('sc-secondary',secondary);
    item.append(control,node('span',label));
    return item;
  }
  function action(label,callback,secondary=false) {
    footer().hidden=false;
    footer().append(standalone(label,actionIcons[label],callback,secondary));
  }
  function portrait(id, className='') {
    const img=node('img','',className);
    img.src=shoulderMotionAssets[id].front;
    img.alt='';
    return img;
  }
  function stopSound() {
    generation++;
    shoulderPlayer.stop();
  }


  function exit() {
    closeDialog(false,false);
    closeRoleModal(false);
    unlocked=false;
    show('home');
  }

  function open({fromReminder=false}={}) {
    if (!canOpenPrototypeTool('neck_shoulder_care')) return;
    if (currentPageId===page) return;
    if (!goTo(page)) return;
    if (fromReminder) logAction('肩颈保健 · 从活动提醒打开工具');
  }

  function holdControl(control, complete, onProgress) {
    control.addEventListener('contextmenu',event=>event.preventDefault());
    return installPressAndHold(control,1200,complete,onProgress);
  }

  function home() {
    if (locked&&!unlocked) {
      show('locked',title,()=>goTo('page-home'));
      formTitle('工具已锁定','使用设备验证后打开。');
      action('模拟设备解锁',()=>{unlocked=true;home();});
      return;
    }
    show('home');
    const plan=chosenPlan();
    const hero=node('section','','hero-launch sc-home-launch');
    const header=node('div','','sc-launch-head');
    const meta=node('div','','sc-launch-meta');
    const roleBtn=button('',()=>openRoleModal(roleBtn),'sc-home-role-trigger');
    roleBtn.setAttribute('aria-label','切换陪伴角色，当前为'+shoulderCoaches[coach].name);
    roleBtn.append(portrait(coach,'sc-home-role-avatar'),node('span',shoulderCoaches[coach].name,'sc-home-role-name'));
    meta.append(node('h2',plan.name,'sc-plan-label'),roleBtn);
    header.append(meta,node('p',plan.lessons.length+' 个动作 · 约 '+planDurationMinutes(plan)+' 分钟','sc-help'));
    hero.append(header);
    if (trainingUsesAudio()) {
      const busy=node('div','','sc-pc-busy');
      busy.append(node('strong','PC 肌训练进行中'),standalone('返回 PC 肌训练','link',openTrainingSession));
      hero.append(busy);
    } else {
      const launch=node('div','','sc-training-launch');
      const start=shoulderIcon('长按开始训练','play',()=>{});
      start.setAttribute('aria-describedby','shoulder-hold-hint');
      const hint=node('p','长按开始训练','sc-launch-hint');
      hint.id='shoulder-hold-hint';
      const ring=node('div','','sc-launch-ring');
      ring.innerHTML='<svg viewBox="0 0 120 120" aria-hidden="true"><circle class="sc-launch-track" cx="60" cy="60" r="55"/><circle class="sc-launch-arc" cx="60" cy="60" r="55" pathLength="1" stroke-dasharray="1" stroke-dashoffset="1"/></svg>';
      const arc=ring.querySelector('.sc-launch-arc');
      ring.append(start);
      cancelHold=holdControl(start,()=>requestStart(start),value=>{
        arc.setAttribute('stroke-dashoffset',String(1-value));
      });
      launch.append(ring,hint);
      hero.append(launch);
    }
    content().append(hero);
  }

  function shortcut(label, detail, activate, kind='chevron') {
    const item=node('section','','sc-shortcut');
    const copy=node('div','','sc-shortcut-copy');
    copy.append(node('strong',label),node('small',detail));
    const icon=shoulderIcon(label+' '+detail,kind,activate);
    item.append(copy,icon);
    shoulderCell(item,icon);
    return item;
  }

  function back() {
    if (byId('modal-shoulder-role')?.classList.contains('show')) {closeRoleModal();return;}
    if (byId('modal-voice-picker').classList.contains('show')) {closeVoicePickerModal();return;}
    if (byId('modal-reminder-picker').classList.contains('show')) {closeReminderPicker();return;}
    if (closeDialog()) return;
    if (active()) return;
    goTo('page-home');
  }

  function plans() {
    show('plans','训练计划',home);
    for (const [id,plan] of Object.entries(shoulderTrainingPlans)) {
      const row=shortcut(plan.name,plan.lessons.length+' 个动作 · 约 '+planDurationMinutes(plan)+' 分钟',
        ()=>planDetails(id),id===planKey?'checked':'chevron');
      if (id===planKey) row.querySelector('small').append(' · 当前计划');
      card(row);
    }
  }

  function planDetails(id) {
    const plan=shoulderTrainingPlans[id];
    show('plan',plan.name,plans);
    for (const [index,key] of plan.lessons.entries()) {
      const lesson=shoulderLessons[key];
      const detail=[lesson.group,lessonDosageText(lesson)].filter(Boolean).join(' · ');
      const row=button('',()=>lessonDetails(key,()=>planDetails(id)),'sc-lesson-row');
      row.append(node('strong',(index+1)+'. '+lesson.title),node('small',detail));
      card(row);
    }
    if (planKey!==id) {
      const applyBtn=button('使用这个计划',()=>{
        planKey=id;
        remember('shoulder-training-plan',id);
        home();
      },'sc-primary-cta');
      footer().hidden=false;
      footer().append(applyBtn);
    }
  }

  function lessonDetails(id,returnTo) {
    const lesson=shoulderLessons[id];
    show('lesson',lesson.title,returnTo);
    if (lesson.group) formTitle('目标肌群 · '+lesson.group);
    mountLessonDemo([id]);
    if (lesson.setup) card(node('p',lesson.setup));
    if (lesson.steps) {
      const steps=node('ol','','sc-lessons');
      for(const step of lesson.steps) steps.append(node('li',step));
      card(steps);
    }
    if (lesson.caution) {
      const warn=node('p','安全提示：'+lesson.caution,'sc-caution');
      card(warn);
    }
  }

  function mountLessonDemo(ids) {
    const motion=node('div','','sc-motion');
    const stage=node('div','','sc-guide-stage sc-demo-stage');
    const badge=node('div','','sc-anatomy-badge');
    const info=node('p','','sc-help');
    const controls=node('div','','sc-guide-controls');
    let rig, animation, lesson=ids[0], showShell=true, playing=false, demoStamp=0;
    const playBtn=shoulderIcon('播放动作示范','play',()=>{
      if (playing) stopDemo();
      else playDemo();
    });
    playBtn.classList.add('sc-stage-play');
    const shellToggle=button('隐藏躯体',()=>{
      showShell=!showShell;
      shellToggle.textContent=showShell?'隐藏躯体':'显示躯体';
      shellToggle.setAttribute('aria-pressed',String(!showShell));
      rig?.setShellVisible?.(showShell);
    },'sc-shell-toggle');
    shellToggle.setAttribute('aria-pressed','false');
    motion.append(stage,badge,shellToggle,playBtn);
    const demoCues={
      chin:['neck_chin_action','neck_chin_return'], scap:['neck_scap_action','neck_scap_return'],
      chest:['neck_chest_action','neck_chest_return'], roll:['shoulder_roll',null],
      turn:[null,'neck_chin_return'], back:[null,'neck_chin_return'],
      nod:['shoulder_nod','neck_chin_return'], raise:['shoulder_raise','shoulder_lower'],
      wall:['shoulder_wall_in','shoulder_wall_out']
    };
    function syncPlayIcon() {
      shoulderLabelControl(playBtn,playing?'暂停动作示范':'播放动作示范');
      playBtn.replaceChildren(shoulderGlyph(playing?'pause':'play'));
    }
    function stopDemo() {
      playing=false;
      demoStamp++;
      cancelAnimationFrame(animation);
      stopSound();
      syncPlayIcon();
      badge.classList.remove('is-active');
    }
    const fail=()=>{
      stopDemo();
      rig?.dispose();
      rig=null;
      stage.replaceChildren(node('p','三维解剖动画暂时无法加载。','sc-render-error'));
      playBtn.disabled=true;
    };
    function setLesson(next) {
      stopDemo();
      lesson=next;
      const item=shoulderLessons[lesson];
      info.textContent=item.tip;
      badge.textContent='三维解剖 · '+(item.group||item.title);
      rig?.pose(lesson,0);
      for(const pick of controls.querySelectorAll('[data-lesson]')) pick.setAttribute('aria-pressed',String(pick.dataset.lesson===lesson));
    }
    function speakDemo(cueKey, tone, token) {
      if (!cueKey || trainingUsesAudio()) return;
      const seq=tone?[[tone],[cueKey,coach]]:[[cueKey,coach]];
      shoulderPlayer.sequence(seq,()=>playing&&demoStamp===token&&!trainingUsesAudio()).catch(()=>{});
    }
    function playDemo() {
      if (!rig) return;
      stopDemo();
      playing=true;
      const token=++demoStamp;
      syncPlayIcon();
      const start=performance.now();
      const item=shoulderLessons[lesson];
      const sides=item.bilateral?2:1;
      const rolling=lesson==='roll';
      const moveSec=rolling?(item.rollSec??3):(item.move??2);
      const holdSec=rolling?0:(item.hold??3);
      const relSec=rolling?0:(item.releaseSec??2);
      const length=rolling?moveSec:(moveSec+holdSec+relSec);
      let lastCueKey='';
      function frame(now) {
        if (!playing||demoStamp!==token) return;
        const time=Math.min((now-start)/1000,length*sides);
        const cycle=Math.min(sides-1,Math.floor(time/length));
        const seconds=time-cycle*length;
        const phase=rolling||seconds<moveSec?'move':seconds<moveSec+holdSec?'hold':'return';
        const elapsed=seconds-(phase==='return'?moveSec+holdSec:phase==='hold'?moveSec:0);
        const duration=rolling?moveSec:phase==='hold'?holdSec:phase==='return'?relSec:moveSec;
        const [amount,beat]=shoulderMovement({type:phase,seconds:duration},elapsed);
        const sideVal=cycle===0?1:-1;
        rig.pose(lesson,amount,sideVal,phase,beat);
        badge.classList.toggle('is-active',phase==='move'||phase==='hold');
        const cueTag=cycle+'/'+phase;
        if (cueTag!==lastCueKey) {
          lastCueKey=cueTag;
          const [onCue,offCue]=demoCues[lesson]||[];
          if (phase==='move') {
            const moveKey=onCue??('neck_'+lesson+'_'+(sideVal===1?'left':'right'));
            speakDemo(moveKey,'up',token);
          } else if (phase==='return' && offCue) {
            speakDemo(offCue,'down',token);
          }
        }
        if (time<length*sides) animation=requestAnimationFrame(frame);
        else {
          playing=false;
          syncPlayIcon();
          badge.classList.remove('is-active');
        }
      }
      animation=requestAnimationFrame(frame);
    }
    for (const id of ids.length>1?ids:[]) {
      const row=shoulderActionRow(shoulderLessons[id].title,'eye',()=>{setLesson(id);playDemo();});
      row.querySelector('button').dataset.lesson=id;
      controls.append(row);
    }
    card(motion,controls,info);
    if (mediaFailure) fail();
    else {
      try {
        rig=mountShoulderCoach(stage,coach,fail);
        rig.ready.catch(()=>{if(stage.isConnected) fail();});
      }
      catch {fail();}
    }
    setLesson(lesson);
    releaseChapter=()=>{stopDemo();rig?.dispose();rig=null;};
  }

  let roleModalOrigin=null;
  function playRoleGreeting(id, guard) {
    stopSound();
    stopPreview();
    const stamp=generation;
    if (!trainingUsesAudio()) {
      shoulderPlayer.sequence([['greeting',id]],()=>generation===stamp&&!trainingUsesAudio()&&guard()).catch(()=>{});
    }
  }

  function applyRoleSelection(id) {
    coach=id;
    remember('system-role',id);
    remember('shoulder-coach',id);
    syncSystemRoleSummary();
    selectVoicePack(shoulderPacks.find(pack=>pack.coach===id),false);
  }

  function renderRoleModalList() {
    const list=byId('shoulder-role-list');
    if (!list) return;
    list.replaceChildren();
    for (const [id, info] of Object.entries(shoulderCoaches)) {
      const selected=id===coach;
      const item=node('div','','sc-role-modal-item'+(selected?' is-selected':''));
      item.tabIndex=0;
      item.setAttribute('role','button');
      item.setAttribute('aria-pressed',String(selected));
      const meta=node('div','','sc-role-modal-meta');
      meta.append(node('strong',info.name),node('small',info.style,'muted'));
      const speak=shoulderIcon('播放 '+info.name+' 欢迎语音','volume',event=>{
        event.stopPropagation();
        playRoleGreeting(id,()=>byId('modal-shoulder-role')?.classList.contains('show'));
      });
      const choose=()=>{
        applyRoleSelection(id);
        renderRoleModalList();
        if (currentPageId===page && view==='home') home();
      };
      item.addEventListener('click',choose);
      item.addEventListener('keydown',event=>{
        if (event.target!==item) return;
        if (event.key==='Enter'||event.key===' ') {event.preventDefault();choose();}
      });
      item.append(portrait(id,'sc-role-modal-avatar'),meta,speak);
      list.append(item);
    }
  }

  function openRoleModal(origin) {
    const modal=byId('modal-shoulder-role');
    if (!modal) return;
    roleModalOrigin=origin||document.activeElement;
    renderRoleModalList();
    byId(page).inert=true;
    modal.classList.add('show');
    modal.querySelector('.sc-start-dialog')?.focus();
  }

  function closeRoleModal(restoreFocus=true) {
    const modal=byId('modal-shoulder-role');
    if (!modal || !modal.classList.contains('show')) return;
    stopSound();
    modal.classList.remove('show');
    byId(page).inert=false;
    if (restoreFocus && roleModalOrigin?.isConnected) roleModalOrigin.focus();
    roleModalOrigin=null;
  }

  function refreshVoice() {}

  function selectSystemRole(id, focusIndex) {
    applyRoleSelection(id);
    renderRoleSettings();
    playRoleGreeting(id,()=>currentPageId==='page-role-settings');
    const buttons=byId('role-settings-content')?.querySelectorAll('.role-card button');
    if (buttons && buttons[focusIndex]) buttons[focusIndex].focus();
  }

  function renderRoleSettings() {
    const host=byId('role-settings-content');
    if (!host) return;
    host.replaceChildren();
    const list=node('div','','role-card-list');
    Object.entries(shoulderCoaches).forEach(([id, info], index)=>{
      const cardEl=node('section','','card role-card');
      const selected=id===coach;
      const choice=shoulderIcon(info.name+' '+info.style,selected?'checked':'select',()=>selectSystemRole(id,index));
      choice.setAttribute('aria-pressed',String(selected));
      const meta=node('div','','role-card-meta');
      meta.append(
        node('strong',info.name),
        node('small',info.style,'muted'),
        node('p','「'+info.greeting+'」','role-card-greeting')
      );
      cardEl.append(portrait(id,'role-card-photo'),meta,choice);
      shoulderCell(cardEl,choice);
      list.append(cardEl);
    });
    host.append(list);
  }

  function openRoleSettings(parent='page-sys-settings') {
    roleSettingsParent=parent;
    goTo('page-role-settings','进入系统设置 → 角色设置');
  }

  function returnFromRoleSettings() {
    stopSound();
    if (roleSettingsParent==='shoulder-settings') {
      if (goTo(page)) settings(home);
    } else {
      goTo('page-sys-settings',undefined,{keepScroll:true});
    }
  }

  function settings(returnTo=home) {
    stopSound();
    show('settings','设置',returnTo);
    const info=shoulderCoaches[coach];
    const roleCard=node('div','','sc-role-jump');
    const roleMeta=node('div','','sc-role-jump-meta');
    roleMeta.append(
      node('strong','陪伴角色 · '+info.name),
      node('small',info.style+' · 前往系统设置切换','muted sc-option-detail')
    );
    const jump=shoulderIcon('前往系统设置修改角色','chevron',()=>openRoleSettings('shoulder-settings'));
    roleCard.append(portrait(coach,'sc-role-jump-avatar'),roleMeta,jump);
    shoulderCell(roleCard,jump);
    card(roleCard);
    const enabled=reminderTimes.filter(item=>item.enabled).length;
    const entry=shoulderActionRow('活动提醒','clock',()=>reminderList(()=>settings(returnTo)));
    entry.querySelector('.sc-action-label').append(node('small',enabled?'已开启 '+enabled+' 个时段':'暂无开启的时段','muted sc-option-detail'));
    card(entry);
  }

  function readShoulderReminders() {
    const saved=restore('shoulder-reminder-list',null);
    if (Array.isArray(saved)) return saved;
    const defaults=[
      {id:'default_morning',title:'上午肩颈活动',time:'10:30',enabled:false},
      {id:'default_afternoon',title:'下午肩颈放松',time:'15:30',enabled:false},
      {id:'default_evening',title:'晚间舒展放松',time:'20:30',enabled:false}
    ];
    const time=restore('shoulder-reminder-time',null);
    const enabled=restore('shoulder-reminder',false);
    if (time||enabled) {
      const legacyTime=time??'15:30';
      const match=defaults.find(item=>item.time===legacyTime);
      if (match) match.enabled=enabled;
      else defaults.push({id:'previous',title:'活动提醒',time:legacyTime,enabled});
    }
    return defaults;
  }

  function persistReminders() {
    remember('shoulder-reminder-list',reminderTimes);
    if (!reminderTimes.some(item=>item.enabled)) byId('sim-shoulder-notification').hidden=true;
  }

  function reminderList(returnTo=()=>settings()) {
    show('reminders','活动提醒',returnTo);
    const list=node('div','','reminder-list');
    for (const reminder of [...reminderTimes].sort((a,b)=>a.time.localeCompare(b.time))) {
      list.append(createReminderCell(reminder,{
        edit:()=>editReminder(reminder,returnTo),
        toggle:enabled=>{reminder.enabled=enabled;persistReminders();},
        remove:()=>{
          reminderTimes=reminderTimes.filter(item=>item.id!==reminder.id);
          persistReminders();
          reminderList(returnTo);
        }
      },true));
    }
    if (!reminderTimes.length) list.append(node('p','暂无提醒','muted'));
    const hint=node('p',notificationText(),'sc-help');
    hint.id='shoulder-reminder-hint';
    hint.hidden=reminderPermission;
    content().append(list,hint);
    footer().hidden=false;
    footer().append(button('＋ 添加提醒时间',()=>editReminder(null,returnTo),'cta-btn'));
  }

  function editReminder(reminder,returnTo) {
    openReminderPicker(reminder,{defaultTitle:'肩颈活动提醒',onTime:(time,title)=>{
      if (reminderTimes.some(item=>item.id!==reminder?.id&&item.time===time)) return '该时刻已有提醒，请选择其他时间。';
      if (reminder) Object.assign(reminder,{time,title});
      else reminderTimes.push({id:'custom-'+Date.now(),title,time,enabled:true});
      persistReminders();
      reminderList(returnTo);
      return '';
    }});
  }

  function handbook(returnTo=home) {
    show('handbook','保养手册',returnTo);
    formTitle('肩颈保养手册');
    const groups=new Map();
    for (const [id, chapter] of Object.entries(shoulderHandbook)) {
      if (!groups.has(chapter.group)) {
        const section=node('section','','sc-handbook-group');
        section.append(node('h3',chapter.group));
        const list=node('div','','sc-list');
        section.append(list);
        groups.set(chapter.group,list);
        content().append(section);
      }
      groups.get(chapter.group).append(shortcut(chapter.title,chapter.summary,()=>openChapter(id,()=>handbook(returnTo))));
    }
  }
  function openRefsModal(sources) {
    const modal=byId('modal-shoulder-refs');
    const list=byId('shoulder-refs-list');
    if (!modal||!list) return;
    list.replaceChildren(...sources.map(openChapterSource));
    byId(page).inert=true;
    modal.classList.add('show');
    modal.querySelector('.sc-start-dialog')?.focus();
  }

  function closeRefsModal() {
    const modal=byId('modal-shoulder-refs');
    if (!modal||!modal.classList.contains('show')) return;
    modal.classList.remove('show');
    byId(page).inert=false;
  }

  function openChapter(id, returnTo=handbook) {
    const chapter=shoulderHandbook[id];
    show('chapter','保养手册',returnTo);
    const refsBtn=byId('shoulder-refs');
    if (refsBtn && chapter.sources?.length) {
      refsBtn.hidden=false;
      refsBtn.onclick=()=>openRefsModal(chapter.sources);
    }
    formTitle(chapter.title,chapter.description);
    if (id==='motion'||id==='sleep') {
      releaseChapter=mountShoulderGuide(id, content(),mediaFailure);
    } else if (id==='upper'||id==='front') {
      mountLessonDemo(id==='upper'?['chest']:shoulderTrainingPlans.front.lessons);
    } else if (chapter.photo) {
      const picture=node('figure','','sc-handbook-photo');
      const photo=node('img');
      photo.src='shoulder-care-media/'+chapter.photo+'-guide.webp';
      photo.alt=chapter.title+'示意照片';
      const marker=node('span','','sc-photo-marker');
      marker.setAttribute('aria-hidden','true');
      picture.append(photo,marker);
      const picks=node('div','','sc-guide-controls');
      function highlight(index) {
        const [x,y]=chapter.points[index];
        marker.style.left=x+'%';
        marker.style.top=y+'%';
        Array.from(picks.querySelectorAll('button')).forEach((control,i)=>control.setAttribute('aria-pressed',String(i===index)));
      }
      chapter.tags.forEach((tag,index)=>picks.append(shoulderActionRow(tag,'focus',()=>highlight(index))));
      card(picture,picks);
      highlight(0);
    }
    const checks=chapter.checks.map(([heading,body])=>{
      const section=node('section','','sc-handbook-checks');
      section.append(node('strong',heading),node('p',body));
      return section;
    });
    card(...checks);
    if (id!=='urgent') action('查看停止和就医提示',()=>openChapter('urgent',()=>openChapter(id,returnTo)),true);
  }


  function openDialog(kind,origin,actions) {
    dialogId='modal-shoulder-'+kind;
    dialogOrigin=origin;
    byId('shoulder-'+kind+'-actions').replaceChildren(...actions);
    byId(page).inert=true;
    byId(dialogId).classList.add('show');
    byId(dialogId).querySelector('.sc-start-dialog').focus();
  }

  function closeDialog(restoreFocus=true, resumeAfterStop=true) {
    if (!dialogId) return false;
    const stop=dialogId==='modal-shoulder-stop';
    byId(dialogId).classList.remove('show');
    byId(page).inert=false;
    dialogId=null;
    if (restoreFocus&&dialogOrigin?.isConnected) dialogOrigin.focus();
    dialogOrigin=null;
    if (stop&&resumeAfterStop&&!wasPaused) workout?.resume();
    return true;
  }

  function requestStart(origin) {
    if (trainingUsesAudio()||dialogId) return;
    const plan=chosenPlan();
    const seconds=buildShoulderTimeline(plan,trainingProfile()).reduce((sum,phase)=>sum+phase.seconds,0);
    const whole=Math.round(seconds);
    const duration=[Math.floor(whole/60),whole%60];
    const posture=plan.lessons.includes('wall')?'坐姿与站姿':'坐姿';
    byId('shoulder-start-plan').textContent='计划 · '+plan.name+'（'+plan.lessons.length+' 项动作）';
    byId('shoulder-start-posture').textContent='体位 · '+posture+' · 预计 '+duration[0]+' 分 '+duration[1]+' 秒';
    openDialog('start',origin,[
      button('取消',()=>closeDialog(),'sc-text-button'),
      button('确认开始',()=>{
        closeDialog(false);
        if (!trainingUsesAudio()) beginTraining(plan);
      },'sc-text-button sc-text-primary')
    ]);
  }

  function beginTraining(plan) {
    show('training',plan.name);
    const controls=node('div','','sc-training-controls');
    const pauseControl=button('',()=>{
      if (workout.paused) workout.resume();
      else workout.pause();
    },'sc-workout-toggle');
    const stop=button('长按终止',()=>{},'sc-workout-stop');
    cancelHold=holdControl(stop,()=>{
      wasPaused=workout.paused;
      workout.pause();
      openDialog('stop',stop,[
        button('取消',()=>closeDialog(),'sc-text-button'),
        button('确认终止',()=>{
          closeDialog(false,false);
          clearWorkout();
          home();
        },'sc-text-button sc-text-danger')
      ]);
    },value=>{
      stop.style.setProperty('--hold-fill',value*100+'%');
      stop.textContent=value?'蓄力终止…':'长按终止';
    });
    controls.append(stop,pauseControl);
    footer().append(controls);
    footer().hidden=false;
    const syncControls=()=>{
      const paused=content().classList.contains('sc-workout-paused');
      const loading=content().dataset.phase==='countdown';
      const label=paused?'继续训练':'暂停';
      shoulderLabelControl(pauseControl,label);
      pauseControl.replaceChildren(shoulderGlyph(paused?'play':'pause'),node('span',label));
      pauseControl.disabled=loading&&!paused;
    };
    workout=mountShoulderWorkout(content(),plan,coach,trainingProfile(),{
      canLoad:()=>!mediaFailure,
      onComplete:()=>{
        const voice=trainingProfile();
        const roleInfo=shoulderCoaches[coach];
        clearWorkout();
        show('complete','训练结束',home);
        const cheer=node('div','','sc-complete-role');
        const cheerCopy=node('div');
        cheerCopy.append(node('strong',plan.name+' · 已完成'),node('p','已完成 '+plan.lessons.length+' 个动作。'+roleInfo.name+'提醒你：平时久坐记得多活动肩颈。','muted'));
        cheer.append(portrait(coach,'sc-complete-avatar'),cheerCopy);
        card(cheer);
        action('返回训练首页',home);
        const stamp=generation;
        shoulderPlayer.sequence([['change'],['shoulder_done',voice]],()=>stamp===generation).catch(()=>{});
      }
    });
    content().addEventListener('shoulderplayback',syncControls);
    releaseChapter=()=>content().removeEventListener('shoulderplayback',syncControls);
    syncControls();
    renderManagedToolAvailability();
  }

  function clearWorkout() {
    workout?.dispose();
    workout=null;
    renderManagedToolAvailability();
  }

  function pause() {
    workout?.pause();
  }

  function toggleLock() {
    locked=!locked;
    unlocked=false;
    remember('shoulder-lock',locked);
    byId('shoulder-lock-badge').hidden=!locked;
    byId('shoulder-lock-setting').setAttribute('aria-pressed',String(locked));
    byId('shoulder-lock-setting').textContent='肩颈保健隐私锁 · '+(locked?'已开启':'已关闭');
  }
  function simulateReminder() {
    const scheduled=reminderTimes.filter(item=>item.enabled).sort((a,b)=>a.time.localeCompare(b.time))[0];
    if (!scheduled || !reminderPermission || toolIsHidden('neck_shoulder_care')) {
      logAction('肩颈保健 · 活动提醒当前未发送');
      return;
    }
    const notification=byId('sim-shoulder-notification');
    notification.hidden=false;
    notification.onclick=()=>{notification.hidden=true;open({fromReminder:true});};
    logAction('肩颈保健 · '+scheduled.time+' 模拟提醒已送达');
  }
  function toggleReminderPermission(control) {
    reminderPermission=!reminderPermission;
    control.textContent='肩颈提醒权限 · '+(reminderPermission?'允许':'关闭');
    if (!reminderPermission) byId('sim-shoulder-notification').hidden=true;
    if (currentPageId===page&&view==='reminders') {
      const hint=byId('shoulder-reminder-hint');
      hint.textContent=notificationText();
      hint.hidden=reminderPermission;
    }
  }


  function setFailure(control) {
    mediaFailure=!mediaFailure;
    control.textContent='肩颈教学素材 · '+(mediaFailure?'加载失败':'正常');
    if (mediaFailure&&active()) content().dispatchEvent(new Event('shoulderrenderfailure'));
  }

  function observePc(session, connected) {
    if (!session) {
      if (pcSession) {++pcGeneration;shoulderPlayer.stop('pc');}
      pcSession=null;pcPhase=null;
      return;
    }
    if (pcSession!==session) {pcSession=session;pcPhase=null;}
    const profile=voiceProfile(session.voiceId);
    if (!profile) return;
    if (session.paused||session.confirmingStop||!connected) {
      if (pcPhase!==null) {++pcGeneration;shoulderPlayer.stop('pc');pcPhase=null;}
      return;
    }
    const stamp=[session.phase,session.intro,session.index,session.set,session.rep].join('/');
    if (stamp===pcPhase) return;
    pcPhase=stamp;
    const keys={
      countdown:[['count'],['countdown_'+session.intro,profile]],
      contract:[['up'],['contract',profile]],
      relax:[['down'],['relax_short',profile]],
      rest:[['change'],['rest',profile]],
      complete:[['change'],['complete',profile]]
    };
    shoulderPlayer.stop('pc');
    const token=++pcGeneration;
    shoulderPlayer.sequence(keys[session.phase],()=>pcGeneration===token&&pcSession===session,'pc').catch(()=>{});
  }
  return {page,init,open,home,back,exit,settings,reminderList,renderRoleSettings,openRoleSettings,returnFromRoleSettings,openRoleModal,closeRoleModal,closeRefsModal,refreshVoice,trainingVoiceId,active,pause,toggleLock,simulateReminder,toggleReminderPermission,setFailure,
    observePc};
})();
function openRoleSettings(parent='page-sys-settings') { shoulderCare.openRoleSettings(parent); }
function returnFromRoleSettings() { shoulderCare.returnFromRoleSettings(); }
