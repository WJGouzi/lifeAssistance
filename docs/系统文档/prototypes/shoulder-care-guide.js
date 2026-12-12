function mountShoulderGuide(chapter, parent, unavailable) {
  const card=node('section','','card sc-card');
  const imageFrame=node('div','','sc-guide-stage');
  const isSleep=chapter==='sleep';
  const options=isSleep?['仰卧','侧卧','枕头偏高']:['转头','转身'];
  const label=node('p',isSleep?'观察枕头、头部和肩线的位置。':'观察肩线是否随头部一起转动。','muted');
  card.append(imageFrame,label);
  parent.append(card);
  function fallback() {
    const image=node('img');
    image.src='shoulder-care-media/'+chapter+'-static.png';
    image.alt=isSleep?'图例显示枕头支撑头颈':'图例标出头部和肩线的相对方向';
    imageFrame.replaceChildren(image);
    label.textContent='静态图示 · '+label.textContent;
  }
  if (unavailable || !window.THREE) {
    fallback();
    return ()=>{};
  }

  const T=window.THREE;
  let renderer;
  try {
    renderer=new T.WebGLRenderer({alpha:false,antialias:true});
  } catch {
    fallback();
    return ()=>{};
  }
  renderer.setPixelRatio(Math.min(window.devicePixelRatio||1,2));
  renderer.setClearColor(0xe6eeeb,1);
  renderer.outputColorSpace=T.SRGBColorSpace;
  const canvas=renderer.domElement;
  canvas.setAttribute('aria-label','拖动观察三维图示，方向键也可旋转');
  canvas.tabIndex=0;
  imageFrame.append(canvas);

  const scene=new T.Scene();
  const camera=new T.OrthographicCamera(-3,3,2.25,-2.25,.1,50);
  camera.position.set(0,0,10);
  scene.add(new T.AmbientLight(0xffffff,1.65));
  const light=new T.DirectionalLight(0xffffff,2.7);
  light.position.set(-3,4,6);
  scene.add(light);
  const rim=new T.DirectionalLight(0xcdedee,1.3);
  rim.position.set(4,2,-5);
  scene.add(rim);

  const base=new T.Group();
  const upper=new T.Group();
  const neck=new T.Group();
  scene.add(base);
  base.add(upper);
  upper.add(neck);
  const geometry={
    ball:new T.SphereGeometry(1,28,20),
    box:new T.BoxGeometry(1,1,1),
    cylinder:new T.CylinderGeometry(1,1,1,18)
  };
  const colors={skin:0xe3b499, shirt:0x517d79, pillow:0xe7aa6a, hair:0x363e43, bedding:0xb5d0cb, line:0x225f62};
  const materials=Object.fromEntries(Object.entries(colors).map(([key,color])=>[key,new T.MeshStandardMaterial({color,roughness:.75})]));
  function shape(group, kind, color, xyz, size) {
    const mesh=new T.Mesh(geometry[kind], materials[color]);
    mesh.position.set(...xyz);
    mesh.scale.set(...size);
    group.add(mesh);
    return mesh;
  }
  let pillow;
  if (isSleep) {
    shape(base,'box','bedding',[0,-.94,0],[5.3,.33,2.25]);
    shape(upper,'ball','shirt',[.92,0,0],[1.67,.43,.67]);
    shape(upper,'ball','shirt',[.12,-.06,0],[.56,.45,.73]);
    shape(upper,'ball','line',[.18,.15,.59],[.065,.065,.065]);
    shape(neck,'ball','skin',[-.64,0,0],[.51,.21,.26]);
    shape(neck,'ball','skin',[-1.18,.07,0],[.44,.39,.36]);
    shape(neck,'ball','hair',[-1.40,.05,-.07],[.31,.375,.36]);
    shape(neck,'ball','skin',[-1.13,.40,.02],[.065,.105,.068]);
    shape(neck,'ball','skin',[-1.22,.05,.34],[.077,.105,.044]);
    upper.position.y=-.33;
    pillow=shape(base,'ball','pillow',[-1.28,-.61,0],[.79,.16,.74]);
  } else {
    shape(upper,'ball','shirt',[0,-.87,0],[1.47,.91,.62]);
    shape(upper,'ball','shirt',[0,-1.27,0],[1.21,.85,.65]);
    for (const x of [-1.02,1.02]) shape(upper,'ball','line',[x,-.57,.42],[.075,.075,.075]);
    shape(neck,'cylinder','skin',[0,-.27,0],[.37,.84,.35]);
    shape(neck,'ball','skin',[0,.55,0],[.61,.79,.54]);
    shape(neck,'ball','skin',[0,.50,.49],[.095,.14,.17]);
    shape(neck,'ball','hair',[0,.85,-.09],[.616,.54,.49]);
    shape(neck,'ball','hair',[0,.35,-.45],[.52,.67,.19]);
  }
  const yawStart=isSleep?-.28:.28;
  const pitchStart=isSleep?.2:.08;
  let yaw=yawStart;
  let pitch=pitchStart;
  let selected=0;
  let pointer;
  let frame;
  let disposed=false;
  let start=0;
  const reduceMotion=matchMedia('(prefers-reduced-motion: reduce)').matches;
  const buttons=node('div','','sc-guide-controls');

  function draw() {
    base.rotation.set(pitch,yaw,0,'XYZ');
    renderer.render(scene,camera);
  }

  function size() {
    const width=imageFrame.clientWidth;
    const height=imageFrame.clientHeight;
    if (!width||!height||disposed) return;
    camera.left=-2.55*width/height;
    camera.right=2.55*width/height;
    camera.top=2.55;
    camera.bottom=-2.55;
    camera.updateProjectionMatrix();
    renderer.setSize(width,height,false);
    draw();
  }

  function rotate(dx,dy) {
    yaw+=dx*.012;
    pitch=Math.min(.94,Math.max(-.94,pitch+dy*.012));
    draw();
  }
  function compare(endpoint) {
    if (isSleep) {
      upper.rotation.x=endpoint===1?-1.25:0;
      upper.position.y=endpoint===1?-.14:-.33;
      neck.position.y=endpoint===2?.24:0;
      pillow.scale.y=endpoint===2?.40:endpoint===1?.32:.16;
      return;
    }
    const turn=endpoint*.03;
    upper.rotation.y=selected===1?turn:0;
    neck.rotation.y=selected===0?turn:0;
  }
  function applySelection(index, animate=true) {
    selected=index;
    Array.from(buttons.querySelectorAll('[data-guide-choice]'))
      .forEach((control,i)=>control.setAttribute('aria-pressed',String(i===index)));
    if (isSleep) {
      label.textContent=['仰卧时，观察头颈是否获得支撑。','侧卧时，观察枕头是否填上肩与头之间的空隙。',
        '偏高图示，比较头部相对肩线的位置。'][index];
      compare(index);
      draw();
      return;
    }
    cancelAnimationFrame(frame);
    if (reduceMotion||!animate) {compare(14);draw();return;}
    start=performance.now();
    function step(now) {
      const fraction=Math.min(1,(now-start)/390);
      compare(14*Math.sin(fraction*Math.PI/2));
      draw();
      if (fraction<1) frame=requestAnimationFrame(step);
    }
    frame=requestAnimationFrame(step);
  }
  options.forEach((name,index)=>{
    const row=shoulderActionRow(name,isSleep?'bed':'rotate',()=>applySelection(index));
    row.querySelector('button').dataset.guideChoice='';
    buttons.append(row);
  });
  buttons.append(shoulderIcon('重置视角','reset',()=>{
    yaw=yawStart;pitch=pitchStart;draw();
  }));
  card.append(buttons);
  canvas.addEventListener('pointerdown',event=>{
    if (!event.isPrimary||event.button!==0) return;
    pointer={id:event.pointerId,x:event.clientX,y:event.clientY};
    canvas.setPointerCapture(event.pointerId);
  });
  canvas.addEventListener('pointermove',event=>{
    if (event.pointerId!==pointer?.id) return;
    rotate(event.clientX-pointer.x,event.clientY-pointer.y);
    pointer.x=event.clientX;pointer.y=event.clientY;
  });
  for (const name of ['pointerup','pointercancel','lostpointercapture']) {
    canvas.addEventListener(name,event=>{if(event.pointerId===pointer?.id) pointer=null;});
  }
  canvas.addEventListener('keydown',event=>{
    const delta={ArrowLeft:[-10,0],ArrowRight:[10,0],ArrowUp:[0,-10],ArrowDown:[0,10]}[event.key];
    if (!delta) return;
    event.preventDefault();
    rotate(...delta);
  });
  canvas.addEventListener('webglcontextlost',event=>{
    event.preventDefault();
    cancelAnimationFrame(frame);
    if(!disposed) {buttons.remove();fallback();}
  });
  const observer=new ResizeObserver(size);
  observer.observe(imageFrame);
  applySelection(0,false);
  return ()=>{
    disposed=true;
    observer.disconnect();
    cancelAnimationFrame(frame);
    Object.values(geometry).forEach(geo=>geo.dispose());
    Object.values(materials).forEach(mat=>mat.dispose());
    renderer.dispose();
  };
}
