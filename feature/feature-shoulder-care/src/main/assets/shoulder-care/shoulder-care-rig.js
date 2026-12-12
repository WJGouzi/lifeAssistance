function mountShoulderCoach(container, _coach, onFailure, {interactive=true, workoutMode=false}={}) {
  const T=window.THREE;
  const renderer=new T.WebGLRenderer({antialias:true,alpha:true,powerPreference:'high-performance'});
  renderer.setPixelRatio(Math.min(devicePixelRatio||1,2));
  renderer.setClearAlpha(0);
  renderer.outputColorSpace=T.SRGBColorSpace;
  renderer.toneMapping=T.ACESFilmicToneMapping;
  renderer.toneMappingExposure=1.15;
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
  const keyLight=new T.DirectionalLight(0xe7faff,2.75);
  const fillLight=new T.DirectionalLight(0xa8a2ff,.82);
  const edgeLight=new T.DirectionalLight(0xe091ff,1.52);
  keyLight.position.set(-4,2.8,6);
  fillLight.position.set(4,-4,4);
  edgeLight.position.set(2,2,-6);
  scene.add(new T.HemisphereLight(0xd6ecff,0x5953a0,1.05),keyLight,fillLight,edgeLight);

  const orbit=new T.Group();
  const landmarks=new T.Group();
  const actor=new T.Group();
  const guideGroup=new T.Group();
  scene.add(orbit);
  orbit.add(landmarks);
  landmarks.add(actor,guideGroup);
  const vector=(x=0,y=0,z=0)=>new T.Vector3(x,y,z);
  function decode(data, Type) {
    return new Type(Uint8Array.from(atob(data),char=>char.charCodeAt(0)).buffer);
  }

  const resources=[];
  const track=item=>{resources.push(item);return item;};

  // Layer 0: Sculpted body shell with solid head/limbs/features and localized anatomical window over target muscle.
  const geometry=track(new T.BufferGeometry());
  const values=decode(shoulderRigData.vertices,Float32Array);
  geometry.setAttribute('position',new T.BufferAttribute(values,3));
  geometry.setAttribute('skinIndex',new T.BufferAttribute(decode(shoulderRigData.skin,Uint8Array),4));
  geometry.setAttribute('skinWeight',new T.BufferAttribute(decode(shoulderRigData.weights,Uint8Array),4,true));
  geometry.setIndex(new T.BufferAttribute(decode(shoulderRigData.indices,Uint16Array),1));
  geometry.computeVertexNormals();

  const shellWindowCenter={value:new T.Vector3(0,5.6,0)};
  const shellWindowRadius={value:1.65};
  const lessonShellWindows={
    chin:[0,6.15,.28,1.35],
    nod:[0,6.22,.28,1.35],
    turn:[0,6.12,.30,1.45],
    scap:[0,4.95,-.25,1.85],
    roll:[0,5.75,.05,1.85],
    back:[0,4.35,-.15,1.95],
    chest:[0,4.58,.75,1.90],
    raise:[0,5.15,.25,1.95],
    wall:[0,4.78,.65,2.10]
  };

  const shellMat=track(new T.MeshStandardMaterial({
    color:0x6d89c4,
    emissive:0x1b2b52,
    emissiveIntensity:.18,
    roughness:.46,
    metalness:.06,
    transparent:true,
    opacity:.42,
    depthWrite:false,
    side:T.FrontSide
  }));
  shellMat.onBeforeCompile=shader=>{
    shader.uniforms.uWinCenter=shellWindowCenter;
    shader.uniforms.uWinRadius=shellWindowRadius;
    shader.vertexShader=`varying vec3 vShellNorm;
      varying vec3 vShellBindPos;
    `+shader.vertexShader.replace('#include <begin_vertex>',`#include <begin_vertex>
      vShellBindPos=position;
    `).replace('#include <defaultnormal_vertex>',`#include <defaultnormal_vertex>
      vShellNorm=normalize(transformedNormal);
    `);
    shader.fragmentShader=`uniform vec3 uWinCenter;
      uniform float uWinRadius;
      varying vec3 vShellNorm;
      varying vec3 vShellBindPos;
    `+shader.fragmentShader.replace('#include <color_fragment>',`#include <color_fragment>
      float fresnel=pow(1.-clamp(abs(vShellNorm.z),0.,1.),1.85);
      float winDist=length(vShellBindPos-uWinCenter);
      float winMask=smoothstep(uWinRadius*0.35,uWinRadius*1.35,winDist);
      diffuseColor.rgb=mix(diffuseColor.rgb,vec3(.66,.92,1.0),fresnel*.62);
      float baseAlpha=mix(0.15,0.44,winMask);
      diffuseColor.a=clamp(baseAlpha+fresnel*mix(0.24,0.38,winMask),0.14,0.78);
    `);
  };

  const defs=shoulderRigData.bones;
  function buildBoneTree(rootGroup) {
    const list=defs.map(({name})=>{const bone=new T.Bone();bone.name=name;return bone;});
    const map=Object.fromEntries(list.map(bone=>[bone.name,bone]));
    defs.forEach(({head,parent},i)=>{
      const bone=list[i];
      bone.position.fromArray(head);
      if (parent>=0) {
        bone.position.sub(vector(...defs[parent].head));
        list[parent].add(bone);
      } else rootGroup.add(bone);
    });
    return {list,map};
  }

  const mainRig=buildBoneTree(actor);
  const bones=mainRig.list;
  const byName=mainRig.map;

  const worldHeads=Object.fromEntries(defs.map(({name,head})=>[name,vector(...head)]));
  const neutral=bones.map(bone=>bone.position.clone());
  const sharedSkeleton=new T.Skeleton(bones);
    const model=new T.SkinnedMesh(geometry,shellMat);
  model.frustumCulled=false;
  model.renderOrder=20;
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

  // Layer 2 (Enhancement c): Deep cool teal rest -> vivid warm coral-amber contraction + rhythmic breathing pulse.
  const muscleBaseColor=new T.Color(0x1f7e86);
  const muscleActiveColor=new T.Color(0xeb6e44);
  const musclePeakColor=new T.Color(0xff9b6a);
  const muscleRestEmissive=new T.Color(0x0b2d33);
  const muscleActiveEmissive=new T.Color(0x9e3918);
  const musclePeakEmissive=new T.Color(0xc95224);
  const contextMuscleColor=new T.Color(0x5257a6);
  const contextMuscleEmissive=new T.Color(0x232659);
  const midMuscleColor=new T.Color();
  const midEmissiveColor=new T.Color();

  const muscleGroups={};
  const partAnchors={};

  function enhanceMuscleMaterial(mat, uniformActivation, uniformBreath) {
    mat.onBeforeCompile=shader=>{
      shader.uniforms.uAct=uniformActivation;
      shader.uniforms.uBreath=uniformBreath;
      shader.vertexShader=`uniform float uAct;
        uniform float uBreath;
        varying vec3 vMusclePos;
        varying vec3 vMuscleNorm;
      `+shader.vertexShader.replace('#include <begin_vertex>',`#include <begin_vertex>
        vMusclePos=position;
        transformed+=normalize(objectNormal)*(uAct*(0.026+0.008*uBreath));
      `).replace('#include <defaultnormal_vertex>',`#include <defaultnormal_vertex>
        vMuscleNorm=normalize(transformedNormal);
      `);
      shader.fragmentShader=`uniform float uAct;
        uniform float uBreath;
        varying vec3 vMusclePos;
        varying vec3 vMuscleNorm;
      `+shader.fragmentShader.replace('#include <color_fragment>',`#include <color_fragment>
        float fiber=sin((vMusclePos.y*32.0+vMusclePos.x*15.0+vMusclePos.z*11.0))*(0.09+0.045*uAct);
        diffuseColor.rgb*=1.0+fiber;
        float mRim=pow(1.0-clamp(abs(vMuscleNorm.z),0.0,1.0),2.05);
        vec3 rimTint=mix(vec3(0.38,0.84,0.88),vec3(1.0,0.80,0.60),uAct);
        diffuseColor.rgb=mix(diffuseColor.rgb,rimTint,mRim*(0.16+0.24*uAct*(0.8+0.2*uBreath)));
      `).replace('#include <emissivemap_fragment>',`#include <emissivemap_fragment>
        float eRim=pow(1.0-clamp(abs(vMuscleNorm.z),0.0,1.0),2.2);
        vec3 eTint=mix(vec3(0.06,0.30,0.34),vec3(0.72,0.28,0.12),uAct);
        totalEmissiveRadiance+=eTint*(eRim*(0.14+0.30*uAct)+uAct*uBreath*0.16);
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
    const breathUniform={value:.5};
    const mat=track(new T.MeshStandardMaterial({
      color:muscleBaseColor.clone(),
      emissive:muscleRestEmissive.clone(),
      emissiveIntensity:.16,
      roughness:.48,
      metalness:.05,
      transparent:true,
      opacity:.98,
      depthWrite:true,
      side:T.DoubleSide
    }));
    enhanceMuscleMaterial(mat,actUniform,breathUniform);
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
    muscleGroups[part.role].push({name:part.name,side:part.side,mat,mesh,actUniform,breathUniform});
  }

  if (typeof shoulderAnatomyData!=='undefined' && shoulderAnatomyData?.parts) {
    for (const part of shoulderAnatomyData.parts) decodeAnatomyPart(part);
  }

  // Enhancement (b): 3D motion direction arrows & arc ribbons anchored around the moving anatomy.
  const arrowForwardMat=track(new T.MeshBasicMaterial({
    color:0x64f5d8,
    transparent:true,
    opacity:0,
    depthWrite:false,
    depthTest:false
  }));
  const arrowReturnMat=track(new T.MeshBasicMaterial({
    color:0x7cc4ff,
    transparent:true,
    opacity:0,
    depthWrite:false,
    depthTest:false
  }));

  function makeCurveArrow(points, radius=.036, coneR=.098, coneH=.24) {
    const curve=new T.CatmullRomCurve3(points.map(p=>vector(...p)));
    const shaftGeo=track(new T.TubeGeometry(curve,22,radius,8,false));
    const headGeo=track(new T.ConeGeometry(coneR,coneH,12));
    const grp=new T.Group();
    const shaft=new T.Mesh(shaftGeo,arrowForwardMat);
    const head=new T.Mesh(headGeo,arrowForwardMat);
    shaft.renderOrder=24;
    head.renderOrder=25;
    const tip=curve.getPoint(1);
    const tangent=curve.getTangent(1).normalize();
    head.position.copy(tip).addScaledVector(tangent,coneH*.35);
    head.quaternion.setFromUnitVectors(vector(0,1,0),tangent);
    grp.add(shaft,head);
    grp.visible=false;
    guideGroup.add(grp);
    return {grp,shaft,head};
  }

  // All coordinates are in `landmarks` space (actor sits at y=-3.84 when seated, y=0 when standing).
  const SY=-3.84;
  const lessonArrows={
    // Seated chin tuck: horizontal backward glide arrow beside jawline + subtle return arrow
    chin:{
      fwd:[makeCurveArrow([[.78,6.78+SY,.92],[.78,6.78+SY,.36],[.78,6.78+SY,-.18]])],
      ret:[makeCurveArrow([[.78,6.78+SY,-.14],[.78,6.78+SY,.38],[.78,6.78+SY,.88]])]
    },
    // Wall chin nod: gentle downward nod arc near chin/cheek
    nod:{
      fwd:[makeCurveArrow([[.76,7.08+SY,.98],[.76,6.84+SY,.86],[.76,6.56+SY,.62]])],
      ret:[makeCurveArrow([[.76,6.56+SY,.62],[.76,6.84+SY,.86],[.76,7.08+SY,.98]])]
    },
    // Scapular retraction: bilateral inward-backward arrows on upper back toward spine
    scap:{
      fwd:[
        makeCurveArrow([[1.55,5.05+SY,-.52],[1.02,5.05+SY,-.68],[.46,5.05+SY,-.72]]),
        makeCurveArrow([[-1.55,5.05+SY,-.52],[-1.02,5.05+SY,-.68],[-.46,5.05+SY,-.72]])
      ],
      ret:[
        makeCurveArrow([[.48,5.05+SY,-.72],[1.02,5.05+SY,-.66],[1.52,5.05+SY,-.50]]),
        makeCurveArrow([[-.48,5.05+SY,-.72],[-1.02,5.05+SY,-.66],[-1.52,5.05+SY,-.50]])
      ]
    },
    // Backward shoulder roll: circular up -> back -> down loop outside both shoulders
    roll:{
      fwd:[
        makeCurveArrow([[1.86,5.36+SY,.42],[1.86,5.88+SY,.34],[1.86,5.94+SY,-.20],[1.86,5.42+SY,-.36],[1.86,5.18+SY,.12]],.034,.09,.22),
        makeCurveArrow([[-1.86,5.36+SY,.42],[-1.86,5.88+SY,.34],[-1.86,5.94+SY,-.20],[-1.86,5.42+SY,-.36],[-1.86,5.18+SY,.12]],.034,.09,.22)
      ],
      ret:[]
    },
    // Gentle left/right head turn: horizontal curved arc around chin/head height
    turn:{
      fwdL:[makeCurveArrow([[-.15,6.88+SY,1.15],[.52,6.88+SY,1.02],[1.02,6.88+SY,.56]])],
      retL:[makeCurveArrow([[1.00,6.88+SY,.58],[.50,6.88+SY,1.02],[-.10,6.88+SY,1.15]])],
      fwdR:[makeCurveArrow([[.15,6.88+SY,1.15],[-.52,6.88+SY,1.02],[-1.02,6.88+SY,.56]])],
      retR:[makeCurveArrow([[-1.00,6.88+SY,.58],[-.50,6.88+SY,1.02],[.10,6.88+SY,1.15]])]
    },
    // Seated upper-back rotation: wider thoracic arc at chest level
    back:{
      fwdL:[makeCurveArrow([[-.30,4.70+SY,1.55],[.75,4.70+SY,1.38],[1.52,4.70+SY,.72]],.042,.11,.26)],
      retL:[makeCurveArrow([[1.48,4.70+SY,.75],[.72,4.70+SY,1.38],[-.22,4.70+SY,1.55]],.042,.11,.26)],
      fwdR:[makeCurveArrow([[.30,4.70+SY,1.55],[-.75,4.70+SY,1.38],[-1.52,4.70+SY,.72]],.042,.11,.26)],
      retR:[makeCurveArrow([[-1.48,4.70+SY,.75],[-.72,4.70+SY,1.38],[.22,4.70+SY,1.55]],.042,.11,.26)]
    },
    // Seated chest expansion: forearms opening outward arcs
    chest:{
      fwd:[
        makeCurveArrow([[1.05,3.55+SY,1.62],[1.85,3.55+SY,1.35],[2.52,3.55+SY,.68]],.038,.10,.24),
        makeCurveArrow([[-1.05,3.55+SY,1.62],[-1.85,3.55+SY,1.35],[-2.52,3.55+SY,.68]],.038,.10,.24)
      ],
      ret:[
        makeCurveArrow([[2.48,3.55+SY,.72],[1.82,3.55+SY,1.35],[1.08,3.55+SY,1.60]],.038,.10,.24),
        makeCurveArrow([[-2.48,3.55+SY,.72],[-1.82,3.55+SY,1.35],[-1.08,3.55+SY,1.60]],.038,.10,.24)
      ]
    },
    // Alternating forward arm raise: upward sweeping arc in front of active arm
    raise:{
      fwdL:[makeCurveArrow([[1.82,2.95+SY,1.05],[1.82,4.15+SY,1.95],[1.82,5.55+SY,1.82]],.040,.105,.25)],
      retL:[makeCurveArrow([[1.82,5.50+SY,1.82],[1.82,4.15+SY,1.95],[1.82,3.00+SY,1.08]],.040,.105,.25)],
      fwdR:[makeCurveArrow([[-1.82,2.95+SY,1.05],[-1.82,4.15+SY,1.95],[-1.82,5.55+SY,1.82]],.040,.105,.25)],
      retR:[makeCurveArrow([[-1.82,5.50+SY,1.82],[-1.82,4.15+SY,1.95],[-1.82,3.00+SY,1.08]],.040,.105,.25)]
    },
    // Wall push-up (standing): torso forward lean toward wall / push-back arrow
    wall:{
      fwd:[makeCurveArrow([[0,5.25,1.25],[0,5.15,2.35],[0,5.05,3.45]],.055,.14,.32)],
      ret:[makeCurveArrow([[0,5.05,3.45],[0,5.15,2.35],[0,5.25,1.25]],.055,.14,.32)]
    }
  };
  const allArrowItems=Object.values(lessonArrows).flatMap(group=>Object.values(group).flat());

  function updateDirectionGuides(id, phase, side, beat, shaped) {
    for (const item of allArrowItems) item.grp.visible=false;
    const spec=lessonArrows[id];
    if (!spec) return;
    const isReturn=phase==='return';
    const isActive=phase==='move'||phase==='hold'||isReturn;
    if (!isActive || (shaped<.02 && phase!=='move')) return;

    const bilateral=id==='turn'||id==='back'||id==='raise';
    const key=bilateral
      ? ((isReturn?'ret':'fwd')+(side>=0?'L':'R'))
      : (isReturn?'ret':'fwd');
    const list=spec[key]||[];
    if (!list.length) return;

    const mat=isReturn?arrowReturnMat:arrowForwardMat;
    const pulse=phase==='hold'
      ? (.52+.22*Math.sin(beat*Math.PI*2))
      : phase==='move'
        ? (.38+.50*Math.sin(Math.min(1,beat)*Math.PI))
        : (.34+.42*Math.sin(Math.min(1,beat)*Math.PI));
    mat.opacity=T.MathUtils.clamp(pulse,0,.88);
    for (const item of list) {
      item.shaft.material=mat;
      item.head.material=mat;
      item.grp.visible=true;
    }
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

  // Enhancement (c): Stronger contrast + rhythmic breathing wave during muscle engagement & hold.
  function updateMuscles(id, activation, side, phase, beat) {
    const targets=new Set(lessonMuscles[id]||[]);
    const contexts=new Set(lessonContextMuscles[id]||[]);
    const sideAware=sideAwareLessons.has(id);
    const breathWave=phase==='hold'
      ? (.5+.5*Math.sin(beat*Math.PI*3 - Math.PI*.5))
      : phase==='move'
        ? (.35+.65*activation)
        : (.35+.35*activation);

    for (const [key, entries] of Object.entries(muscleGroups)) {
      const isTarget=targets.has(key);
      const isContext=contexts.has(key);
      for (const entry of entries) {
        entry.mesh.visible=isTarget||isContext;
        if (!entry.mesh.visible) continue;
        if (isContext && !isTarget) {
          entry.actUniform.value=0;
          entry.breathUniform.value=.2;
          entry.mat.color.copy(contextMuscleColor);
          entry.mat.emissive.copy(contextMuscleEmissive);
          entry.mat.emissiveIntensity=.05;
          entry.mat.opacity=.11;
          entry.mat.depthWrite=false;
          entry.mesh.renderOrder=7;
          continue;
        }
        const sideFactor=sideAware && side!==0 ? (entry.side===side?1:.18) : 1;
        const level=T.MathUtils.clamp(activation*sideFactor,0,1);
        const pulseBoost=level>.15 ? breathWave : 0;
        entry.actUniform.value=level;
        entry.breathUniform.value=pulseBoost;

        midMuscleColor.copy(muscleBaseColor).lerp(muscleActiveColor,Math.min(1,level*1.12));
        if (level>.55) midMuscleColor.lerp(musclePeakColor,((level-.55)/.45)*(.55+.45*pulseBoost));
        entry.mat.color.copy(midMuscleColor);

        midEmissiveColor.copy(muscleRestEmissive).lerp(muscleActiveEmissive,level);
        if (level>.55) midEmissiveColor.lerp(musclePeakEmissive,((level-.55)/.45)*pulseBoost);
        entry.mat.emissive.copy(midEmissiveColor);
        entry.mat.emissiveIntensity=.14+level*(.26+.18*pulseBoost);
        entry.mat.opacity=sideAware && side!==0 && entry.side!==side ? .36 : .99;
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

  // Presets: [yaw, pitch, baseY, baseHalfHeight, baseZ]
  // Note: when seated, actor is at y=-3.84 (head crown y=+4.65, chin/neck y=+2.6, shoulders y=+1.7, chest y=+0.8);
  // when standing (wall), actor is at y=0 (feet y=-8.17, shoulders y=+5.25, head crown y=+8.49).
  // baseY & baseZ place the target exercise anatomy and full moving limbs right at canvas center (0,0).
  const presets={
    chin:[1.28,.04,2.62,2.42,.15],
    nod:[1.26,.05,2.68,2.42,.10],
    turn:[.14,.05,2.48,2.52,.15],
    roll:[.36,.08,1.88,2.65,.05],
    scap:[2.80,.10,1.42,2.75,-.10],
    back:[.52,.12,.92,3.25,.15],
    chest:[.20,.08,.75,3.35,.25],
    raise:[.40,.08,1.08,3.48,.35],
    wall:[1.58,.06,.32,8.75,2.35]
  };
  // Enhancement (e): Gentle camera push-in keeping target anatomy centered without clipping crown, elbows, or feet.
  const zoomFocus={
    chin:{zoom:.12,dy:.10},
    nod:{zoom:.12,dy:.12},
    turn:{zoom:.10,dy:.08},
    roll:{zoom:.10,dy:.08},
    scap:{zoom:.11,dy:.04},
    back:{zoom:.09,dy:.04},
    chest:{zoom:.09,dy:.02},
    raise:{zoom:.08,dy:.12},
    wall:{zoom:.08,dy:.25}
  };
  const secondAngles={chin:.68,scap:2.32,turn:.74,roll:1.28,back:1.02,chest:.84,nod:1.58,raise:1.10,wall:1.22};
  let yaw=0,pitch=0,userYawOffset=0,baseHalfHeight=3.2,zoomFactor=1,focusOffsetY=0,current;
  let shellVisible=true;
  let drag=null,disposed=false;
  const worldQ=new T.Quaternion(), inverseQ=new T.Quaternion();
  const worldPosition=bone=>bone.getWorldPosition(vector());
  const bodyAxis=(rigRoot,x,y,z)=>vector(x,y,z).applyQuaternion(rigRoot.getWorldQuaternion(new T.Quaternion()));

  function aimOn(rigMap, rigRoot, name, next, direction, parent) {
    const bone=rigMap[name];
    const local=parent?parent.getWorldQuaternion(worldQ):rigRoot.getWorldQuaternion(worldQ);
    const want=direction.clone().applyQuaternion(local)
      .applyQuaternion(bone.parent.getWorldQuaternion(inverseQ).invert()).normalize();
    const from=neutral[bones.indexOf(byName[next])].clone().normalize();
    bone.quaternion.setFromUnitVectors(from,want);
    bone.updateWorldMatrix(false,true);
  }
  const aimAtOn=(rigMap, rigRoot, name, next, worldTarget)=>{
    aimOn(rigMap,rigRoot,name,next,worldTarget.clone().sub(worldPosition(rigMap[name])),scene);
  };

  function updateProjection() {
    if (disposed||!container.clientWidth||!container.clientHeight) return;
    const width=container.clientWidth,height=container.clientHeight;
    const aspect=width/height;
    const h=baseHalfHeight*zoomFactor;
    camera.left=-h*aspect;camera.right=h*aspect;
    camera.top=h;camera.bottom=-h;
    camera.updateProjectionMatrix();
  }
  function fit() {
    if (disposed||!container.clientWidth||!container.clientHeight) return;
    const width=container.clientWidth,height=container.clientHeight;
    updateProjection();
    renderer.setSize(width,height,false);
    paint();
  }
  function paint() {
    if (disposed) return;
    if (current) {
      const preset=presets[current];
      landmarks.position.y=-preset[2]-focusOffsetY;
      landmarks.position.z=-(preset[4]||0);
    }
    updateProjection();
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
    shellVisible=Boolean(visible);
    model.visible=shellVisible;
    paint();
  }

  function setLegOn(rigMap, rigRoot, side, stand) {
    const sign=side==='L'?1:-1;
    aimOn(rigMap,rigRoot,'upperleg01.'+side,'upperleg02.'+side,stand?vector(sign*.06,-1,0):vector(sign*.04,-.03,1));
    aimOn(rigMap,rigRoot,'lowerleg01.'+side,'lowerleg02.'+side,vector(sign*(stand?.06:.03),-1,.02));
  }
  function armOn(rigMap, rigRoot, side, upper, lower) {
    aimOn(rigMap,rigRoot,'upperarm01.'+side,'upperarm02.'+side,upper);
    aimOn(rigMap,rigRoot,'lowerarm01.'+side,'lowerarm02.'+side,lower);
  }
  function wallArmOn(rigMap, rigRoot, side) {
    const sign=side==='L'?1:-1;
    const clav='upperarm01.'+side;
    const elbow='lowerarm01.'+side;
    const wrist='wrist.'+side;
    const start=worldPosition(rigMap[clav]);
    const target=landmarks.localToWorld(vector(sign*1.68,4.30,4.79));
    const along=target.clone().sub(start);
    const upper=2.29, lower=2.22;
    const distance=Math.min(upper+lower-.025,along.length());
    along.normalize();
    const reach=(upper**2-lower**2+distance**2)/(2*distance);
    const bend=bodyAxis(rigRoot,sign*.42,-.91,0);
    bend.addScaledVector(along,-bend.dot(along)).normalize();
    const joint=start.clone().addScaledVector(along,reach).addScaledVector(bend,Math.sqrt(Math.max(0,upper**2-reach**2)));
    aimAtOn(rigMap,rigRoot,clav,'upperarm02.'+side,joint);
    aimAtOn(rigMap,rigRoot,elbow,'lowerarm02.'+side,target);
    const hand=rigMap[wrist];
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

  // Enhancement (a): Clearer, safe rehabilitation-grade motion amplitudes + accentuated end-range dwell plateau.
  function shapeAmplitude(fraction, phase) {
    const f=T.MathUtils.clamp(fraction,0,1);
    if (phase==='hold') return 1;
    // Smooth power curve that arrives cleanly at peak and dwells briefly at end-range so posture difference reads clearly
    return 1 - Math.pow(1 - f, 1.45);
  }

  function applyRigPose(rigList, rigMap, rigRoot, id, shaped, side, phase, beat) {
    for (let i=0;i<rigList.length;i++) {
      rigList[i].position.copy(neutral[i]);
      rigList[i].quaternion.identity();
    }
    const standing=id==='wall';
    rigRoot.position.set(0,standing?0:-3.84,standing?.13:0);
    if (standing) {
      const lean=.075+shaped*.215;
      rigRoot.rotation.x=lean;
      rigRoot.position.y=-8.18*(1-Math.cos(lean));
      rigRoot.position.z=8.18*Math.sin(lean);
    } else rigRoot.rotation.x=0;
    rigRoot.updateWorldMatrix(true,true);

    if (id==='chin') {
      // Clear horizontal posterior glide ("double-chin" retraction) while keeping gaze level
      rigMap.neck01.position.z-=shaped*.11;
      rigMap.neck02.position.z-=shaped*.24;
      rigMap.neck03.position.z-=shaped*.10;
      rigMap.head.rotation.x=shaped*.052;
    } else if (id==='nod') {
      // Distinct upper-cervical craniocervical flexion nod against wall
      rigMap.neck03.rotation.x=shaped*.065;
      rigMap.head.rotation.x=shaped*.175;
      rigMap.head.position.z-=shaped*.085;
    } else if (id==='turn') {
      // ~38 degrees combined cervical rotation per side
      rigMap.neck02.rotation.y=side*shaped*.14;
      rigMap.neck03.rotation.y=side*shaped*.26;
      rigMap.head.rotation.y=side*shaped*.27;
    } else if (id==='back') {
      // Distributed thoracic rotation across upper/mid spine + head follow
      rigMap.spine03.rotation.y=side*shaped*.11;
      rigMap.spine02.rotation.y=side*shaped*.26;
      rigMap.spine01.rotation.y=side*shaped*.14;
      rigMap.neck02.rotation.y=side*shaped*.08;
    }

    for (const armSide of ['L','R']) {
      const sign=armSide==='L'?1:-1;
      const collar=rigMap['shoulder01.'+armSide];
      if (id==='scap') {
        collar.position.z-=shaped*.46;
        collar.position.x-=sign*shaped*.26;
        collar.position.y-=shaped*.05;
      } else if (id==='roll' && phase==='move') {
        // Pronounced circular roll with brief apex-posterior emphasis
        const warped=beat + .07*Math.sin(beat*2*Math.PI);
        const angle=warped*2*Math.PI;
        collar.position.y+=Math.sin(angle)*.31;
        collar.position.z-=.33*(1-Math.cos(angle));
      }
      rigRoot.updateWorldMatrix(true,true);
      setLegOn(rigMap,rigRoot,armSide,standing);
      if (standing) {
        wallArmOn(rigMap,rigRoot,armSide);
        continue;
      }
      if (id==='chest') {
        armOn(
          rigMap,rigRoot,armSide,
          vector(sign*(.10+shaped*.18),-1,.13-shaped*.16),
          vector(sign*(-.16+shaped*1.08),-.26,.99-shaped*.44)
        );
      } else if (id==='raise' && sign===side) {
        const angle=shaped*1.32;
        armOn(
          rigMap,rigRoot,armSide,
          vector(sign*.09,-Math.cos(angle),Math.sin(angle)),
          vector(sign*.05,-Math.cos(angle+.18),Math.sin(angle+.18))
        );
      } else if (id==='back') {
        armOn(rigMap,rigRoot,armSide,vector(sign*.12,-.79,.60),vector(-sign*.77,.56,.12));
      } else {
        armOn(rigMap,rigRoot,armSide,vector(sign*.21,-1,.09),vector(-sign*.038,-.79,.63));
      }
    }
  }

  function configure(id) {
    if (current===id) return;
    current=id;
    const preset=presets[id];
    [yaw,pitch]=preset;
    userYawOffset=0;
    baseHalfHeight=preset[3];
    zoomFactor=1;
    focusOffsetY=0;
    landmarks.position.y=-preset[2];
    landmarks.position.z=-(preset[4]||0);
    wall.visible=id==='wall';
    headrest.visible=id==='nod';
    const win=lessonShellWindows[id]||[0,5.5,0,1.7];
    shellWindowCenter.value.set(win[0],win[1],win[2]);
    shellWindowRadius.value=win[3];
    rebuildCallouts(id);
    fit();
  }

  function pose(id,fraction,side=-1,phase='move',beat=fraction,angleMix=0) {
    configure(id);
    const shaped=id==='roll'?fraction:shapeAmplitude(fraction,phase);
    applyRigPose(bones,byName,actor,id,shaped,side,phase,beat);

    const rollDisp=phase==='move'?Math.sin(beat*Math.PI):0;
    const displacement=id==='roll'?rollDisp:shaped;

    // Smooth camera push-in toward active anatomical region during contraction.
    const zf=zoomFocus[id]||{zoom:.14,dy:.18};
    const camEase=displacement*displacement*(3-2*displacement);
    zoomFactor=1 - zf.zoom*camEase;
    focusOffsetY=zf.dy*camEase;

    // Enhancement (c) & (b): Dynamic breathing muscle contrast + 3D trajectory direction arrows.
    updateMuscles(id,displacement,side,phase,beat);
    updateDirectionGuides(id,phase,side,beat,displacement);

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
