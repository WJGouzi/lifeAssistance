function mountShoulderCoach(container, _coach, onFailure, {interactive=true, workoutMode=false}={}) {
  const T=window.THREE;
  const renderer=new T.WebGLRenderer({antialias:true,alpha:true,powerPreference:'high-performance'});
  renderer.setPixelRatio(Math.min(devicePixelRatio||1,2));
  renderer.setClearAlpha(0);
  renderer.outputColorSpace=T.SRGBColorSpace;
  renderer.toneMapping=T.ACESFilmicToneMapping;
  renderer.toneMappingExposure=1.12;
  const canvas=renderer.domElement;
  canvas.setAttribute('aria-label',workoutMode?'跟练三维解剖示范，支持左右 360 度拖动旋转':'三维人体解剖示范，支持左右 360 度拖动旋转');
  if (interactive) canvas.tabIndex=0;
  container.append(canvas);

  // PC-trainer style SVG leader lines + floating anatomical callout labels.
  const svgNS='http://www.w3.org/2000/svg';
  const leaders=document.createElementNS(svgNS,'svg');
  leaders.setAttribute('class','sc-anatomy-leaders');
  leaders.setAttribute('aria-hidden','true');
  const labelLayer=document.createElement('div');
  labelLayer.className='sc-anatomy-labels';
  labelLayer.setAttribute('aria-hidden','true');
  container.append(leaders,labelLayer);

  const scene=new T.Scene();
  const camera=new T.OrthographicCamera(-6,6,5,-5,.05,120);
  camera.position.set(0,0,45);

  // PC trainer 4-light medical rig with boosted key & rim for crisp muscle pop.
  const keyLight=new T.DirectionalLight(0xe7faff,2.65);
  const fillLight=new T.DirectionalLight(0xa8a2ff,.80);
  const edgeLight=new T.DirectionalLight(0xe091ff,1.45);
  keyLight.position.set(-4,2.8,6);
  fillLight.position.set(4,-4,4);
  edgeLight.position.set(2,2,-6);
  scene.add(new T.HemisphereLight(0xd6ecff,0x5953a0,1.02),keyLight,fillLight,edgeLight);

  const orbit=new T.Group();
  const landmarks=new T.Group();
  const actor=new T.Group();
  scene.add(orbit);
  orbit.add(landmarks);
  landmarks.add(actor);
  const vector=(x=0,y=0,z=0)=>new T.Vector3(x,y,z);
  function decode(data, Type) {
    return new Type(Uint8Array.from(atob(data),char=>char.charCodeAt(0)).buffer);
  }

  const resources=[];
  const track=item=>{resources.push(item);return item;};

  // Layer 0: Ultra-clean translucent ghost human contour shell (never muddies internal muscles).
  const geometry=track(new T.BufferGeometry());
  const values=decode(shoulderRigData.vertices,Float32Array);
  geometry.setAttribute('position',new T.BufferAttribute(values,3));
  geometry.setAttribute('skinIndex',new T.BufferAttribute(decode(shoulderRigData.skin,Uint8Array),4));
  geometry.setAttribute('skinWeight',new T.BufferAttribute(decode(shoulderRigData.weights,Uint8Array),4,true));
  geometry.setIndex(new T.BufferAttribute(decode(shoulderRigData.indices,Uint16Array),1));
  geometry.computeVertexNormals();

  const shellMat=track(new T.MeshStandardMaterial({
    color:0x5e78b8,
    emissive:0x162247,
    emissiveIntensity:.12,
    roughness:.58,
    metalness:.04,
    transparent:true,
    opacity:.09,
    depthWrite:false,
    side:T.FrontSide
  }));
  shellMat.onBeforeCompile=shader=>{
    shader.vertexShader='varying vec3 vShellNorm;\n'+shader.vertexShader.replace('#include <defaultnormal_vertex>',`#include <defaultnormal_vertex>
      vShellNorm=normalize(transformedNormal);
    `);
    shader.fragmentShader='varying vec3 vShellNorm;\n'+shader.fragmentShader.replace('#include <color_fragment>',`#include <color_fragment>
      float fresnel=pow(1.-clamp(abs(vShellNorm.z),0.,1.),2.4);
      diffuseColor.rgb=mix(diffuseColor.rgb,vec3(.56,.88,.98),fresnel*.55);
      diffuseColor.a=clamp(diffuseColor.a+fresnel*.22,0.,.34);
    `);
  };

  const defs=shoulderRigData.bones;
  const bones=defs.map(({name})=>{const bone=new T.Bone();bone.name=name;return bone;});
  const byName=Object.fromEntries(bones.map(bone=>[bone.name,bone]));
  const worldHeads=Object.fromEntries(defs.map(({name,head})=>[name,vector(...head)]));
  defs.forEach(({head,parent},i)=>{
    const bone=bones[i];
    bone.position.fromArray(head);
    if (parent>=0) {
      bone.position.sub(vector(...defs[parent].head));
      bones[parent].add(bone);
    } else actor.add(bone);
  });
  const neutral=bones.map(bone=>bone.position.clone());
  const sharedSkeleton=new T.Skeleton(bones);
  const model=new T.SkinnedMesh(geometry,shellMat);
  model.frustumCulled=false;
  model.renderOrder=1;
  actor.add(model);
  actor.updateMatrixWorld(true);
  model.bind(sharedSkeleton);

  // Layer 1: Real BodyParts3D 4.0 anatomical bones (SkinnedMesh sharing model skeleton — zero detachment!).
  const boneMat=track(new T.MeshStandardMaterial({
    color:0x829ad6,
    emissive:0x263868,
    emissiveIntensity:.14,
    roughness:.74,
    metalness:.06,
    transparent:true,
    opacity:.26,
    depthWrite:false,
    side:T.DoubleSide
  }));
  boneMat.onBeforeCompile=shader=>{
    shader.vertexShader='varying vec3 vBoneNorm;\n'+shader.vertexShader.replace('#include <defaultnormal_vertex>',`#include <defaultnormal_vertex>
      vBoneNorm=normalize(transformedNormal);
    `);
    shader.fragmentShader='varying vec3 vBoneNorm;\n'+shader.fragmentShader.replace('#include <color_fragment>',`#include <color_fragment>
      float bRim=pow(1.-clamp(abs(vBoneNorm.z),0.,1.),2.0);
      diffuseColor.rgb=mix(diffuseColor.rgb,vec3(.72,.84,1.),bRim*.52);
      diffuseColor.a=clamp(diffuseColor.a+bRim*.22,0.,.52);
    `);
  };

  // Layer 2: Calm satin teal -> warm matte coral active muscle palette (zero neon glare, crisp 3D depth).
  const muscleBaseColor=new T.Color(0x2a8f94);
  const muscleActiveColor=new T.Color(0xd97757);
  const musclePeakColor=new T.Color(0xe88c68);
  const muscleRestEmissive=new T.Color(0x103c42);
  const muscleActiveEmissive=new T.Color(0x7a331d);
  const contextMuscleColor=new T.Color(0x575aab);
  const contextMuscleEmissive=new T.Color(0x282a60);

  const muscleGroups={};
  const partAnchors={};

  function enhanceMuscleMaterial(mat, uniformActivation) {
    mat.onBeforeCompile=shader=>{
      shader.uniforms.uAct=uniformActivation;
      shader.vertexShader=`uniform float uAct;
        varying vec3 vMusclePos;
        varying vec3 vMuscleNorm;
      `+shader.vertexShader.replace('#include <begin_vertex>',`#include <begin_vertex>
        vMusclePos=position;
        transformed+=normalize(objectNormal)*(uAct*0.022);
      `).replace('#include <defaultnormal_vertex>',`#include <defaultnormal_vertex>
        vMuscleNorm=normalize(transformedNormal);
      `);
      shader.fragmentShader=`uniform float uAct;
        varying vec3 vMusclePos;
        varying vec3 vMuscleNorm;
      `+shader.fragmentShader.replace('#include <color_fragment>',`#include <color_fragment>
        float fiber=sin((vMusclePos.y*30.0+vMusclePos.x*14.0+vMusclePos.z*10.0))*0.095;
        diffuseColor.rgb*=1.0+fiber;
        float mRim=pow(1.0-clamp(abs(vMuscleNorm.z),0.0,1.0),2.2);
        vec3 rimTint=mix(vec3(0.42,0.84,0.86),vec3(0.96,0.72,0.58),uAct);
        diffuseColor.rgb=mix(diffuseColor.rgb,rimTint,mRim*(0.16+0.14*uAct));
      `).replace('#include <emissivemap_fragment>',`#include <emissivemap_fragment>
        float eRim=pow(1.0-clamp(abs(vMuscleNorm.z),0.0,1.0),2.4);
        vec3 eTint=mix(vec3(0.08,0.34,0.36),vec3(0.48,0.20,0.10),uAct);
        totalEmissiveRadiance+=eTint*eRim*(0.14+0.18*uAct);
      `);
    };
  }

  function decodeAnatomyPart(part) {
    const raw=decode(part.v,Int16Array);
    const positions=new Float32Array(raw.length);
    for (let i=0;i<raw.length;i++) positions[i]=raw[i]*.001;
    const geo=track(new T.BufferGeometry());
    geo.setAttribute('position',new T.BufferAttribute(positions,3));
    geo.setIndex(new T.BufferAttribute(decode(part.i,Uint16Array),1));
    if (part.si && part.sw) {
      geo.setAttribute('skinIndex',new T.BufferAttribute(decode(part.si,Uint8Array),4));
      geo.setAttribute('skinWeight',new T.BufferAttribute(decode(part.sw,Uint8Array),4,true));
    }
    geo.computeVertexNormals();

    const parentBone=byName[part.bone];
    if (parentBone) {
      const anchorObj=new T.Object3D();
      anchorObj.position.fromArray(part.anchor);
      if (part.si && worldHeads[part.bone]) anchorObj.position.sub(worldHeads[part.bone]);
      parentBone.add(anchorObj);
      partAnchors[part.name]=anchorObj;
    }

    const useSkinned=Boolean(part.si && part.sw);
    if (part.role==='bone') {
      const mesh=useSkinned?new T.SkinnedMesh(geo,boneMat):new T.Mesh(geo,boneMat);
      mesh.frustumCulled=false;
      mesh.renderOrder=2;
      if (useSkinned) {
        actor.add(mesh);
        mesh.bind(sharedSkeleton);
      } else if (parentBone) {
        parentBone.add(mesh);
      }
      return;
    }

    const actUniform={value:0};
    const mat=track(new T.MeshStandardMaterial({
      color:muscleBaseColor.clone(),
      emissive:muscleRestEmissive.clone(),
      emissiveIntensity:.16,
      roughness:.52,
      metalness:.04,
      transparent:true,
      opacity:.98,
      depthWrite:true,
      side:T.DoubleSide
    }));
    enhanceMuscleMaterial(mat,actUniform);
    const mesh=useSkinned?new T.SkinnedMesh(geo,mat):new T.Mesh(geo,mat);
    mesh.frustumCulled=false;
    mesh.renderOrder=16;
    if (useSkinned) {
      actor.add(mesh);
      mesh.bind(sharedSkeleton);
    } else if (parentBone) {
      parentBone.add(mesh);
    }
    if (!muscleGroups[part.role]) muscleGroups[part.role]=[];
    muscleGroups[part.role].push({name:part.name,side:part.side,mat,mesh,actUniform});
  }

  if (typeof shoulderAnatomyData!=='undefined' && shoulderAnatomyData?.parts) {
    for (const part of shoulderAnatomyData.parts) decodeAnatomyPart(part);
  }

  const lessonMuscles={
    chin:['deepNeckFlexors'],
    nod:['deepNeckFlexors'],
    scap:['rhomboids'],
    roll:['upperTrapezius'],
    turn:['scm'],
    back:['thoracicErectors'],
    chest:['pectoralis'],
    raise:['anteriorDeltoid'],
    wall:['pectoralis','anteriorDeltoid']
  };
  const lessonContextMuscles={
    chin:['scm'],
    nod:['scm'],
    scap:['upperTrapezius'],
    roll:['rhomboids'],
    turn:['deepNeckFlexors'],
    back:['rhomboids'],
    chest:['anteriorDeltoid'],
    raise:['upperTrapezius'],
    wall:['upperTrapezius']
  };
  const sideAwareLessons=new Set(['turn','raise']);

  const lessonCallouts={
    chin:[['cervical_mid','颈椎','bone','left'],['deepNeckFlexors_L','颈前深层屈肌','muscle','right']],
    nod:[['cervical_upper','上颈椎','bone','left'],['deepNeckFlexors_L','颈前深层屈肌','muscle','right']],
    scap:[['scapula_L','肩胛骨','bone','left'],['rhomboids_R','菱形肌/中下斜方肌','muscle','right']],
    roll:[['clavicle_L','锁骨','bone','left'],['upperTrapezius_R','上斜方肌','muscle','right']],
    turn:[['cervical_mid','颈椎','bone','left'],['scm_L','胸锁乳突肌','muscle','right']],
    back:[['thoracic_upper','胸椎','bone','left'],['thoracicErectors_R','胸椎旁肌群','muscle','right']],
    chest:[['sternum','胸骨','bone','left'],['pectoralis_L','胸大肌','muscle','right']],
    raise:[['clavicle_L','锁骨','bone','left'],['anteriorDeltoid_L','三角肌前束','muscle','right']],
    wall:[['scapula_L','肩胛骨','bone','left'],['pectoralis_L','胸大肌','muscle','right']]
  };

  let activeAnnotations=[];
  function rebuildCallouts(id) {
    leaders.replaceChildren();
    labelLayer.replaceChildren();
    activeAnnotations=[];
    const specs=lessonCallouts[id]||[];
    for (const [anchorKey,text,tint,side] of specs) {
      const anchor=partAnchors[anchorKey];
      if (!anchor) continue;
      const el=document.createElement('span');
      el.textContent=text;
      el.dataset.tint=tint;
      el.style[side]='8px';
      const line=document.createElementNS(svgNS,'polyline');
      line.dataset.tint=tint;
      const dot=document.createElementNS(svgNS,'circle');
      dot.setAttribute('r',tint==='muscle'?'3.4':'2.3');
      dot.dataset.tint=tint;
      leaders.append(line,dot);
      labelLayer.append(el);
      activeAnnotations.push({anchor,el,line,dot,side,tint});
    }
  }

  const projVec=new T.Vector3();
  function updateCallouts() {
    const w=container.clientWidth, h=container.clientHeight;
    if (!w||!h||!activeAnnotations.length) return;
    leaders.setAttribute('viewBox',`0 0 ${w} ${h}`);
    const topSlot={left:workoutMode?14:44, right:workoutMode?14:44};
    for (const item of activeAnnotations) {
      item.anchor.getWorldPosition(projVec);
      projVec.project(camera);
      const sx=(projVec.x*.5+.5)*w;
      const sy=(-projVec.y*.5+.5)*h;
      const ly=Math.max(topSlot[item.side],Math.min(h-36,sy));
      topSlot[item.side]=ly+24;
      item.el.style.top=(ly-10)+'px';
      const lx=item.side==='left'?Math.min(w*.34,item.el.offsetWidth+14):Math.max(w*.66,w-item.el.offsetWidth-14);
      item.dot.setAttribute('cx',sx.toFixed(1));
      item.dot.setAttribute('cy',sy.toFixed(1));
      const elbowX=item.side==='left'?Math.min(sx-6,lx+10):Math.max(sx+6,lx-10);
      item.line.setAttribute('points',`${sx.toFixed(1)},${sy.toFixed(1)} ${elbowX.toFixed(1)},${ly.toFixed(1)} ${lx.toFixed(1)},${ly.toFixed(1)}`);
    }
  }

  function updateMuscles(id, activation, side) {
    const targets=new Set(lessonMuscles[id]||[]);
    const contexts=new Set(lessonContextMuscles[id]||[]);
    const sideAware=sideAwareLessons.has(id);
    for (const [key, entries] of Object.entries(muscleGroups)) {
      const isTarget=targets.has(key);
      const isContext=contexts.has(key);
      for (const entry of entries) {
        entry.mesh.visible=isTarget||isContext;
        if (!entry.mesh.visible) continue;
        if (isContext && !isTarget) {
          entry.actUniform.value=0;
          entry.mat.color.copy(contextMuscleColor);
          entry.mat.emissive.copy(contextMuscleEmissive);
          entry.mat.emissiveIntensity=.06;
          entry.mat.opacity=.12;
          entry.mat.depthWrite=false;
          entry.mesh.renderOrder=7;
          continue;
        }
        const sideFactor=sideAware && side!==0 ? (entry.side===side?1:.22) : 1;
        const level=T.MathUtils.clamp(activation*sideFactor,0,1);
        entry.actUniform.value=level;
        entry.mat.color.copy(muscleBaseColor).lerp(level>.72?musclePeakColor:muscleActiveColor,level);
        entry.mat.emissive.copy(muscleRestEmissive).lerp(muscleActiveEmissive,level);
        entry.mat.emissiveIntensity=.16+level*.22;
        entry.mat.opacity=sideAware && side!==0 && entry.side!==side ? .42 : .98;
        entry.mat.depthWrite=entry.mat.opacity>.8;
        entry.mesh.renderOrder=16;
      }
    }
  }

  // Minimal floating reference planes only when anatomically needed (wall push-up & wall chin nod).
  const cube=track(new T.BoxGeometry(1,1,1));
  const wallMat=track(new T.MeshStandardMaterial({color:0x4f6d99,roughness:.84,transparent:true,opacity:.22,depthWrite:false}));
  const wall=new T.Mesh(cube,wallMat);
  wall.position.set(0,-.45,5.07);
  wall.scale.set(6.1,15.5,.16);
  wall.renderOrder=0;
  landmarks.add(wall);
  const headrest=new T.Mesh(cube,wallMat);
  headrest.position.set(0,2.70,-1.05);
  headrest.scale.set(2.4,4.2,.14);
  headrest.renderOrder=0;
  landmarks.add(headrest);

  const presets={
    chin:[1.28,.04,1.25,2.55],scap:[2.80,.10,.95,2.75],turn:[.14,.05,1.25,2.55],
    roll:[.36,.08,1.10,2.65],back:[.52,.12,.68,3.05],chest:[.20,.08,.95,2.85],
    nod:[1.26,.05,1.25,2.55],raise:[.40,.08,.95,2.95],wall:[1.58,.06,.35,6.4]
  };
  const secondAngles={chin:.68,scap:2.32,turn:.74,roll:1.28,back:1.02,chest:.84,nod:1.58,raise:1.10,wall:1.22};
  let yaw=0,pitch=0,userYawOffset=0,halfHeight=3.2,current;
  let drag=null,disposed=false;
  const worldQ=new T.Quaternion(), inverseQ=new T.Quaternion();
  const worldPosition=bone=>bone.getWorldPosition(vector());
  const bodyAxis=(x,y,z)=>vector(x,y,z).applyQuaternion(actor.getWorldQuaternion(new T.Quaternion()));
  function aim(name, next, direction, parent) {
    const bone=byName[name];
    const local=parent?parent.getWorldQuaternion(worldQ):actor.getWorldQuaternion(worldQ);
    const want=direction.clone().applyQuaternion(local)
      .applyQuaternion(bone.parent.getWorldQuaternion(inverseQ).invert()).normalize();
    const from=neutral[bones.indexOf(byName[next])].clone().normalize();
    bone.quaternion.setFromUnitVectors(from,want);
    bone.updateWorldMatrix(false,true);
  }
  const aimAt=(name, next, worldTarget)=>{
    aim(name,next,worldTarget.clone().sub(worldPosition(byName[name])),scene);
  };
  function fit() {
    if (disposed||!container.clientWidth||!container.clientHeight) return;
    const width=container.clientWidth,height=container.clientHeight;
    const aspect=width/height;
    camera.left=-halfHeight*aspect;camera.right=halfHeight*aspect;
    camera.top=halfHeight;camera.bottom=-halfHeight;
    camera.updateProjectionMatrix();
    renderer.setSize(width,height,false);
    paint();
  }
  function paint() {
    if (disposed) return;
    orbit.rotation.set(pitch,yaw+userYawOffset,0,'XYZ');
    scene.updateMatrixWorld(true);
    renderer.render(scene,camera);
    updateCallouts();
  }
  function reset() {
    [yaw,pitch]=presets[current];
    userYawOffset=0;
    paint();
  }
  function setShellVisible(visible) {
    model.visible=Boolean(visible);
    paint();
  }
  function configure(id) {
    if(current===id) return;
    current=id;
    const preset=presets[id];
    [yaw,pitch]=preset;
    userYawOffset=0;
    landmarks.position.y=-preset[2];
    halfHeight=preset[3];
    wall.visible=id==='wall';
    headrest.visible=id==='nod';
    rebuildCallouts(id);
    fit();
  }
  function setLeg(side, stand) {
    const sign=side==='L'?1:-1;
    aim('upperleg01.'+side,'upperleg02.'+side,stand?vector(sign*.06,-1,0):vector(sign*.04,-.03,1));
    aim('lowerleg01.'+side,'lowerleg02.'+side,vector(sign*(stand?.06:.03),-1,.02));
  }
  function arm(side, upper, lower) {
    aim('upperarm01.'+side,'upperarm02.'+side,upper);
    aim('lowerarm01.'+side,'lowerarm02.'+side,lower);
  }
  function wallArm(side) {
    const sign=side==='L'?1:-1;
    const clav='upperarm01.'+side;
    const elbow='lowerarm01.'+side;
    const wrist='wrist.'+side;
    const start=worldPosition(byName[clav]);
    const target=landmarks.localToWorld(vector(sign*1.68,4.30,4.79));
    const along=target.clone().sub(start);
    const upper=2.29, lower=2.22;
    const distance=Math.min(upper+lower-.025,along.length());
    along.normalize();
    const reach=(upper**2-lower**2+distance**2)/(2*distance);
    const bend=bodyAxis(sign*.42,-.91,0);
    bend.addScaledVector(along,-bend.dot(along)).normalize();
    const joint=start.clone().addScaledVector(along,reach).addScaledVector(bend,Math.sqrt(Math.max(0,upper**2-reach**2)));
    aimAt(clav,'upperarm02.'+side,joint);
    aimAt(elbow,'lowerarm02.'+side,target);
    const hand=byName[wrist];
    const fingers=vector(sign*.111,-.60,.40).normalize();
    const thumb=vector(-sign*.23,-.14,.24);
    thumb.addScaledVector(fingers,-thumb.dot(fingers)).normalize();
    const neutralHand=new T.Matrix4().makeBasis(thumb,fingers,thumb.clone().cross(fingers));
    const inward=vector(-sign,0,0);
    const upward=vector(0,1,0);
    const supportedHand=new T.Matrix4().makeBasis(inward,upward,inward.clone().cross(upward));
    hand.quaternion.copy(hand.parent.getWorldQuaternion(new T.Quaternion()).invert())
      .multiply(landmarks.getWorldQuaternion(new T.Quaternion()))
      .multiply(new T.Quaternion().setFromRotationMatrix(supportedHand.multiply(neutralHand.transpose())));
    hand.updateWorldMatrix(false,true);
  }

  function pose(id,fraction,side=-1,phase='move',beat=fraction,angleMix=0) {
    for (let i=0;i<bones.length;i++) {
      bones[i].position.copy(neutral[i]);
      bones[i].quaternion.identity();
    }
    const standing=id==='wall';
    actor.position.set(0,standing?0:-3.84,standing?.13:0);
    if (standing) {
      const lean=.085+fraction*.16;
      actor.rotation.x=lean;
      actor.position.y=-8.18*(1-Math.cos(lean));
      actor.position.z=8.18*Math.sin(lean);
    } else actor.rotation.x=0;
    actor.updateWorldMatrix(true,true);

    if (id==='chin') {
      byName.neck02.position.z-=fraction*.19;
      byName.head.rotation.x=fraction*.027;
    } else if (id==='nod') {
      byName.head.rotation.x=fraction*.117;
      byName.head.position.z-=fraction*.052;
    } else if (id==='turn') {
      byName.neck03.rotation.y=side*fraction*.24;
      byName.head.rotation.y=side*fraction*.24;
    } else if (id==='back') {
      byName.spine02.rotation.y=side*fraction*.28;
    }
    for (const armSide of ['L','R']) {
      const sign=armSide==='L'?1:-1;
      const collar=byName['shoulder01.'+armSide];
      if(id==='scap') {
        collar.position.z-=fraction*.34;
        collar.position.x-=sign*fraction*.19;
      } else if(id==='roll' && phase==='move') {
        const angle=beat*2*Math.PI;
        collar.position.y+=Math.sin(angle)*.20;
        collar.position.z-=.21*(1-Math.cos(angle));
      }
      actor.updateWorldMatrix(true,true);
      setLeg(armSide,standing);
      if(standing) {
        wallArm(armSide);
        continue;
      }
      if(id==='chest') {
        arm(armSide,vector(sign*.10,-1,.13),vector(sign*(-.16+fraction*.86),-.28,.99-fraction*.28));
      } else if (id==='raise' && sign===side) {
        const angle=fraction*1.04;
        arm(armSide,vector(sign*.095,-Math.cos(angle),Math.sin(angle)),vector(sign*.056,-Math.cos(angle+.16),Math.sin(angle+.16)));
      } else if(id==='back') {
        arm(armSide,vector(sign*.12,-.79,.6),vector(-sign*.77,.56,.12));
      } else {
        arm(armSide,vector(sign*.21,-1,.09),vector(-sign*.038,-.79,.63));
      }
    }
    const activation=id==='roll'?(phase==='move'?Math.sin(beat*Math.PI):0):fraction;
    updateMuscles(id,activation,side);
    configure(id);
    if (workoutMode) {
      const blend=angleMix*angleMix*(3-2*angleMix);
      yaw=presets[id][0]+(secondAngles[id]-presets[id][0])*blend;
    }
    paint();
  }

  // Horizontal 360-degree yaw rotation only; vertical pitch locked so vertical page scroll stays smooth.
  function dragHorizontal(dx) {
    userYawOffset+=dx*.013;
    paint();
  }
  if (interactive) {
    canvas.addEventListener('pointerdown',event=>{
      if(!event.isPrimary||event.button!==0) return;
      drag={id:event.pointerId,x:event.clientX,y:event.clientY,locked:null};
      canvas.setPointerCapture(event.pointerId);
    });
    canvas.addEventListener('pointermove',event=>{
      if(drag?.id!==event.pointerId) return;
      const dx=event.clientX-drag.x;
      const dy=event.clientY-drag.y;
      if (!drag.locked && (Math.abs(dx)>4 || Math.abs(dy)>4)) {
        drag.locked=Math.abs(dx)>=Math.abs(dy)?'x':'y';
      }
      if (drag.locked==='x' || (!drag.locked && Math.abs(dx)>0)) {
        dragHorizontal(dx);
      }
      drag.x=event.clientX;drag.y=event.clientY;
    });
    for(const name of ['pointerup','pointercancel','lostpointercapture']) {
      canvas.addEventListener(name,event=>{if(drag?.id===event.pointerId) drag=null;});
    }
    canvas.addEventListener('keydown',event=>{
      const arrows={ArrowLeft:-14,ArrowRight:14};
      if (!(event.key in arrows)) return;
      event.preventDefault();
      dragHorizontal(arrows[event.key]);
    });
  }
  canvas.addEventListener('webglcontextlost',event=>{event.preventDefault();if(!disposed) onFailure();});
  const observer=new ResizeObserver(fit);
  observer.observe(container);
  const ready=Promise.resolve();
  function dispose() {
    disposed=true;
    observer.disconnect();
    resources.forEach(item=>item.dispose());
    model.skeleton.dispose();
    renderer.dispose();
    leaders.remove();
    labelLayer.remove();
    canvas.remove();
  }
  return {pose,reset,setShellVisible,dispose,ready};
}
