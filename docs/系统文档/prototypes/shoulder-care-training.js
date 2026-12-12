function buildShoulderTimeline(plan, profile) {
  const timing=shoulderTiming;
  const phases=[];
  const words=(word,tone)=>tone?[[tone],[word,profile]]:[[word,profile]];
  const add=(type,index,group,rep,seconds,label,audio=[],side=0)=>phases.push({
    type,id:plan.lessons[index],index,group,rep,seconds,label,audio,side
  });
  for (const count of [3,2,1]) {
    add('countdown',0,1,0,1,'准备',words('countdown_'+count,'count'));
    phases.at(-1).count=count;
  }
  const cues={
    chin:['neck_chin_action','neck_chin_return'], scap:['neck_scap_action','neck_scap_return'],
    chest:['neck_chest_action','neck_chest_return'],
    turn:[null,'neck_chin_return'], back:[null,'neck_chin_return'],
    nod:['shoulder_nod','neck_chin_return'], raise:['shoulder_raise','shoulder_lower'],
    wall:['shoulder_wall_in','shoulder_wall_out']
  };
  plan.lessons.forEach((id,index)=>{
    const lesson=shoulderLessons[id];
    const sets=lesson.sets??timing.sets;
    const reps=lesson.reps??timing.reps;
    const moveSec=lesson.move??timing.move;
    const holdSec=lesson.hold??timing.hold;
    const releaseSec=lesson.releaseSec??timing.release;
    const settleSec=lesson.settle??timing.settle;
    for (let group=1;group<=sets;group++) {
      for (let rep=1;rep<=reps;rep++) {
        const side=rep%2?1:-1;
        const direction=side===1?'左':'右';
        const rotate=id==='turn'||id==='back';
        if (id==='roll') {
          add('move',index,group,rep,lesson.rollSec??timing.roll,lesson.action,words('shoulder_roll','up'));
          add('settle',index,group,rep,lesson.rollSettle??timing.rollSettle,'放松');
          continue;
        }
        const [on,off]=cues[id];
        const moveCue=on??('neck_'+id+'_'+(side===1?'left':'right'));
        const label=rotate?'向'+direction+(id==='turn'?'转头':'转上背'):lesson.action;
        add('move',index,group,rep,moveSec,label,words(moveCue,'up'),side);
        add('hold',index,group,rep,holdSec,'保持',[],side);
        add('return',index,group,rep,releaseSec,lesson.release,words(off,'down'),side);
        add('settle',index,group,rep,settleSec,'放松',[],side);
      }
      if (group<sets) {
        add('rest',index,group,reps,timing.rest,'组间休息',words('shoulder_rest','change'));
      }
    }
    if (index<plan.lessons.length-1) {
      add('transition',index+1,1,0,timing.transition,'换动作',words('shoulder_next','change'));
    }
  });
  return phases;
}

function shoulderMovement(phase, elapsed, delay=0) {
  const beat=Math.max(0,Math.min(1,(elapsed-delay)/(phase.seconds-delay)));
  const ease=(1-Math.cos(Math.PI*beat))/2;
  if (phase.type==='move') return [ease,beat];
  if (phase.type==='hold') return [1,1];
  if (phase.type==='return') return [1-ease,beat];
  return [0,0];
}

function runShoulderTimeline(plan, profile, {onFrame,onPause,onComplete,visualReady}) {
  const phases=buildShoulderTimeline(plan,profile);
  const firstMove=phases.find(phase=>phase.type==='move');
  const unique=new Map(phases.flatMap(phase=>phase.audio).map(pair=>[pair.join('/'),pair]));
  let index=0, elapsed=0, previous=null, frame, paused=false, disposed=false, ready=false;
  let revision=0;
  const delayByTone=new Map();
  const resources=[...unique.values()];

  function paint() {
    const phase=phases[index];
    const tone=phase.audio[0];
    const delay=tone?delayByTone.get(tone[0])??0:0;
    const [fraction,beat]=shoulderMovement(phase,elapsed,delay);
    onFrame(phase,elapsed,fraction,beat,phase.type==='countdown'?firstMove:phases[index+1]);
  }
  function cue() {
    const stamp=++revision;
    shoulderPlayer.stop();
    shoulderPlayer.sequence(phases[index].audio,()=>stamp===revision&&!paused&&!disposed).catch(()=>{});
  }
  function tick(now) {
    if (paused||disposed) return;
    if (previous!==null) elapsed+=(now-previous)/1000;
    previous=now;
    if (elapsed>=phases[index].seconds) {
      index++;
      if (index>=phases.length) {finish();onComplete();return;}
      // Leave a fresh full phase after a slow frame so its voice and action begin together.
      elapsed=0;
      cue();
    }
    paint();
    frame=requestAnimationFrame(tick);
  }
  function finish() {
    disposed=true;
    revision++;
    cancelAnimationFrame(frame);
    shoulderPlayer.stop();
  }
  function pause() {
    if (paused||disposed) return;
    paused=true;
    revision++;
    cancelAnimationFrame(frame);
    shoulderPlayer.stop();
    onPause(true);
  }
  function resume() {
    if (!paused||disposed) return;
    paused=false;
    previous=null;
    onPause(false);
    if (ready) {
      if (elapsed===0) cue();
      frame=requestAnimationFrame(tick);
    }
  }
  paint();
  const audioReady=shoulderPlayer.preload(resources).then(buffers=>resources.forEach(([name,voice],i)=>{
    if (!voice) delayByTone.set(name,buffers[i].duration+.037);
  })).catch(()=>{});
  Promise.all([audioReady,visualReady]).then(()=>{
    if (disposed) return;
    ready=true;
    if (!paused) {
      cue();
      frame=requestAnimationFrame(tick);
    }
  });
  return {pause,resume,finish,get paused(){return paused;}};
}

function mountShoulderWorkout(container, plan, coach, profile, {onComplete,canLoad}) {
  const progress=node('p','','sc-workout-progress');
  const subheading=node('p','','sc-workout-subheading muted');
  const ring=node('div','','ring-wrap sc-workout-ring');
  ring.innerHTML='<svg class="ring-svg" viewBox="0 0 180 180" aria-hidden="true"><circle cx="90" cy="90" r="80" fill="none" stroke="#232c3a" stroke-width="9"/><circle class="sc-ring-arc" cx="90" cy="90" r="80" fill="none" stroke-width="9" stroke-linecap="round" pathLength="1" stroke-dasharray="1"/></svg>';
  const arc=ring.querySelector('.sc-ring-arc');
  const cue=node('strong','准备','sc-workout-cue');
  cue.setAttribute('aria-live','polite');
  const time=node('span','','sc-workout-timer');
  const wave=node('div','','breath-wave');
  wave.setAttribute('aria-hidden','true');
  for (let i=0;i<5;i++) wave.append(node('span','','wave-bar'));
  ring.append(cue,time,wave);
  const clock=node('section','','sc-workout-clock');
  clock.append(subheading,ring);
  const stageWrap=node('div','','sc-motion');
  const stage=node('div','','sc-guide-stage sc-workout-stage');
  const anatomyBadge=node('div','','sc-anatomy-badge');
  stageWrap.append(stage,anatomyBadge);
  const label=node('strong','','sc-workout-rep-label');
  const nextCue=node('span','','muted');
  const details=node('section','','sc-workout-details card');
  const detailHead=node('div','','row-between');
  detailHead.append(label,nextCue);
  const reps=node('div','','rep-dots');
  for (let i=0;i<shoulderTiming.reps;i++) reps.append(node('span','','rep-dot'));
  reps.setAttribute('aria-hidden','true');
  details.append(detailHead,reps);
  container.append(progress,clock,details,stageWrap);

  let rig,timeline,latest,renderReady=false;
  const recovery=node('div','','sc-render-error');
  function fail() {
    timeline?.pause();
    rig?.dispose();
    rig=null;
    renderReady=false;
    stage.append(recovery);
    recovery.replaceChildren(node('span','三维动画加载失败'),shoulderIcon('重新加载动画','reset',()=>{
      load();
    }));
  }
  function load() {
    if (!canLoad()) {
      fail();
      return false;
    }
    try {
      const mounted=mountShoulderCoach(stage,coach,fail,{interactive:true,workoutMode:true});
      rig=mounted;
      return mounted.ready.then(()=>{
        if (rig!==mounted) return;
        renderReady=true;
        recovery.remove();
        if (latest) paint(...latest);
      }).catch(()=>{
        if (rig===mounted) fail();
      });
    } catch {
      fail();
      return false;
    }
  }

  function equalsText(element,value) {
    if(element.textContent!==value) element.textContent=value;
  }
  function paint(phase,elapsed,fraction,beat,next) {
    latest=[phase,elapsed,fraction,beat,next];
    const changed=container.dataset.phase!==phase.type;
    container.dataset.phase=phase.type;
    container.dataset.exercise=phase.id;
    const lesson=shoulderLessons[phase.id];
    const posture=phase.id==='wall'?'站姿':'坐姿';
    const sets=lesson.sets??shoulderTiming.sets;
    const total=lesson.reps??shoulderTiming.reps;
    if (reps.children.length!==total) {
      reps.replaceChildren();
      for (let i=0;i<total;i++) reps.append(node('span','','rep-dot'));
    }
    const countdown=phase.type==='countdown';
    const switching=phase.type==='transition';
    equalsText(progress,'动作 '+(phase.index+1)+'/'+plan.lessons.length+' · '+lesson.title+'（'+posture+'）');
    const sub=countdown?'准备倒计时 · '+posture
      :phase.type==='rest'?'组间休息 · 下一组 '+(phase.group+1)+'/'+sets
      :switching?'下一动作 · '+posture
      :'第 '+phase.group+' / '+sets+' 组 · 第 '+phase.rep+' / '+total+' 次';
    equalsText(subheading,sub);
    equalsText(label,lesson.title+'（'+(lesson.bilateral?'左右各 '+(total/2)+' 次':total+' 次')+'）');
    equalsText(nextCue,next?'下一拍：'+next.label+' '+next.seconds+'s':'');
    equalsText(anatomyBadge,'三维解剖 · '+(lesson.group||lesson.title));
    anatomyBadge.classList.toggle('is-active',phase.type==='move'||phase.type==='hold');
    equalsText(cue,timeline?.paused?'已暂停':phase.label);
    const left=Math.max(0,phase.seconds-elapsed);
    equalsText(time,countdown?String(phase.count):'00:'+left.toFixed(1).padStart(4,'0'));
    arc.setAttribute('stroke-dashoffset',String(countdown?(3-phase.count+elapsed)/3:elapsed/phase.seconds));
    wave.classList.toggle('contracting',phase.type==='move');
    wave.classList.toggle('relaxing',phase.type==='return');
    [...reps.children].forEach((rep,index)=>{
      const done=index+1<phase.rep||['settle','rest'].includes(phase.type)&&index+1===phase.rep;
      rep.classList.toggle('done',done);
      rep.classList.toggle('now',index+1===phase.rep&&!done);
    });
    const angleMix=phase.type==='rest'?Math.min(1,elapsed/.9):phase.group>1?1:0;
    rig?.pose(phase.id,fraction,phase.side,phase.type,beat,angleMix);
    if (changed) container.dispatchEvent(new Event('shoulderplayback'));
  }

  container.addEventListener('shoulderrenderfailure',fail);
  const loaded=load();
  timeline=runShoulderTimeline(plan,profile,{
    onFrame:paint,
    visualReady:loaded||undefined,
    onPause:paused=>{
      container.classList.toggle('sc-workout-paused',paused);
      equalsText(cue,paused?'已暂停':latest[0].label);
      container.dispatchEvent(new Event('shoulderplayback'));
    },
    onComplete
  });
  if (!loaded) timeline.pause();
  return {
    pause:()=>timeline.pause(),
    resume:()=>{if(renderReady) timeline.resume();},
    dispose:()=>{timeline.finish();rig?.dispose();container.removeEventListener('shoulderrenderfailure',fail);},
    get paused(){return timeline.paused;}
  };
}
