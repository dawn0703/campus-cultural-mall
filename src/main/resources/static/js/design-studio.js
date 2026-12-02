(() => {
    const byId = id => document.getElementById('studio-' + id);
    const form = byId('form'), canvas = byId('preview'), status = byId('status'), download = byId('download');
    const styles = {
        wood: ['#f5e4bd', '#5e301c', '#c87936', '秋日木色'], ink: ['#e7eee0', '#193f37', '#568b74', '青绿水墨'],
        poster: ['#f0d7ad', '#672b37', '#d44b38', '复古海报'], tech: ['#101b35', '#d2faff', '#66d4da', '校园科技']
    };
    const formats = { card: [1080, 720, '明信片'], bookmark: [440, 1040, '书签'], badge: [760, 760, '徽章'] };
    const themes = [
        [/丁香|花路|花道|花园|花海|花开|紫藤|樱花/u, 'blossom'], [/银杏|叶|秋|树林/u, 'leaf'], [/雪豹|猫|动物|玩偶/u, 'paw'], [/校园|教学楼|图书馆|青大/u, 'campus'],
        [/算法|计算|科技|星|太空|超算/u, 'circuit']
    ];
    function drawMotif(ctx, kind, x, y, scale, aspect) {
        ctx.save(); ctx.translate(x, y); ctx.scale(scale, scale); ctx.lineWidth = .045;
        if (kind === 'leaf') {
            for (const angle of [-.75, 0, .75]) {
                ctx.save(); ctx.rotate(angle); ctx.beginPath(); ctx.ellipse(0,-.35,.16,.36,0,0,Math.PI*2); ctx.fill(); ctx.restore();
            }
            ctx.beginPath(); ctx.moveTo(-.05,.53); ctx.quadraticCurveTo(.18,.22,0,-.75); ctx.stroke();
        } else if (kind === 'paw') {
            for (let i = 0; i < 4; i++) {
                ctx.beginPath(); ctx.ellipse(-.49 + i*.33, -.27-Math.sin(i*Math.PI/3)*.27,.115,.17,0,0,2*Math.PI); ctx.fill();
            }
            ctx.beginPath(); ctx.ellipse(0,.2,.37,.27,0,0,2*Math.PI); ctx.fill();
        } else if (kind === 'campus') {
            ctx.strokeRect(-.61,-.24,1.22,.65); ctx.strokeRect(-.21,-.52,.42,.93);
            for (let i=0;i<4;i++) for (let j=0;j<2;j++) ctx.fillRect(-.52+i*.31,-.12+j*.22,.11,.1);
        } else if (kind === 'circuit') {
            ctx.strokeRect(-.31,-.31,.62,.62);
            for (let i=0;i<8;i++) {
                ctx.rotate(Math.PI/4); ctx.beginPath(); ctx.moveTo(0,.31); ctx.lineTo(0,.72); ctx.stroke();
                ctx.beginPath(); ctx.arc(0,.77,.065,0,2*Math.PI); ctx.fill();
            }
        } else {
            ctx.beginPath(); ctx.moveTo(-aspect,.44); ctx.lineTo(-.36,-.32); ctx.lineTo(-.06,-.07);
            ctx.lineTo(.29,-.62); ctx.lineTo(aspect,.44); ctx.closePath(); ctx.stroke();
        }
        ctx.restore();
    }
    function seeded(text) {
        let seed = 2166136261;
        for (const ch of text) seed = Math.imul(seed ^ ch.codePointAt(0), 16777619);
        return () => { seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0; return seed / 4294967296; };
    }
    function grain(ctx, w, h, random) {
        for (let i=0;i<Math.min(21000,w*h/30);i++) {
            ctx.fillStyle = i%3 ? '#3d30270e' : '#fffdfa26';
            const x=random()*w,y=random()*h;
            ctx.fillRect(x,y,.5+random()*2,.45+random());
        }
    }
    function blossomArt(ctx, x, y, w, h, idea, style) {
        const rng=seeded(idea+' · '+style);
        const lilac= /樱花/u.test(idea) ? ['#f8c5cb','#d990a4','#a95779','#fff2e8'] : ['#d6c1e5','#ae8ec8','#82679f','#f5e6f1'];
        ctx.save(); ctx.translate(x,y); ctx.beginPath(); ctx.rect(0,0,w,h); ctx.clip();
        const sky=ctx.createLinearGradient(0,0,w,h);
        sky.addColorStop(0,'#dce9e1'); sky.addColorStop(.55,'#f5e9d5'); sky.addColorStop(1,'#9ba99b');
        ctx.fillStyle=sky; ctx.fillRect(0,0,w,h);
        ctx.fillStyle='#6d867865';
        for(let i=0;i<13;i++){const xx=i*w/12;ctx.beginPath();ctx.ellipse(xx,h*.51+rng()*h*.1,w*.078,h*(.07+rng()*.09),0,0,7);ctx.fill();}
        const ground=ctx.createLinearGradient(0,h*.48,0,h);
        ground.addColorStop(0,'#abb397'); ground.addColorStop(1,'#5c7862');
        ctx.fillStyle=ground; ctx.fillRect(0,h*.62,w,h*.38);
        const road=ctx.createLinearGradient(0,h*.51,0,h);
        road.addColorStop(0,'#e9d6b9'); road.addColorStop(1,'#9e8b70'); ctx.fillStyle=road;
        ctx.beginPath();ctx.moveTo(w*.52,h*.52);ctx.bezierCurveTo(w*.55,h*.68,w*.24,h*.8,w*.11,h);
        ctx.lineTo(w*.82,h);ctx.bezierCurveTo(w*.56,h*.85,w*.64,h*.67,w*.545,h*.52);ctx.closePath();ctx.fill();
        for(let i=0;i<44;i++){
            const t=rng(), xx=w*(.53+(rng()-.5)*(.05+t*t*.53)), yy=h*(.54+t*.46);
            ctx.strokeStyle=i%3?'#efe2d15a':'#554e4450';ctx.lineWidth=.35+t*1.6;
            ctx.beginPath();ctx.moveTo(xx,yy);ctx.lineTo(xx+w*(.005+t*.026),yy+1);ctx.stroke();
        }
        function bloom(cx,cy,r,opacity) {
            ctx.globalAlpha=opacity;
            for(let j=0;j<4;j++){
                const angle=j*Math.PI/2+rng()*.25;
                ctx.fillStyle=lilac[(j+Math.floor(rng()*3))%lilac.length];ctx.beginPath();
                ctx.ellipse(cx+Math.cos(angle)*r*.42,cy+Math.sin(angle)*r*.42,r*.53,r*.37,angle,0,7);ctx.fill();
            }
            ctx.fillStyle='#f3cc87';ctx.beginPath();ctx.arc(cx,cy,r*.17,0,7);ctx.fill();
            ctx.globalAlpha=1;
        }
        for (const side of [-1,1]) for(let i=0;i<7;i++) {
            const depth=(i+1)/7, xx=w*(.52+side*(.052+.48*depth)), base=h*(.61+.41*depth), spread=w*(.057+depth*.18);
            const top=base-h*(.22+depth*.7);
            ctx.strokeStyle=['#5c6251','#4c5946','#4e5547'][i%3];ctx.lineCap='round';ctx.lineWidth=1+depth*w*.012;
            ctx.beginPath();ctx.moveTo(xx,base);ctx.quadraticCurveTo(xx+side*spread*.12,(base+top)*.5,xx-side*spread*.15,top);ctx.stroke();
            for(let b=0;b<6;b++){
                const u=b/5, bx=xx+(rng()-.5)*spread*1.7-side*spread*.33, by=top+u*h*(.1+depth*.32);
                ctx.lineWidth=.8+depth*w*.003;ctx.beginPath();ctx.moveTo(xx,by+h*.12);ctx.quadraticCurveTo((xx+bx)*.5,by,bx,by-h*.025);ctx.stroke();
                for(let k=0;k<5;k++){
                    const theta=rng()*Math.PI*2, rad=Math.sqrt(rng())*spread*.34;
                    const cx=bx+Math.cos(theta)*rad,cy=by+Math.sin(theta)*rad;
                    ctx.fillStyle=k%2?'#68826991':'#a5b58a99';ctx.beginPath();ctx.ellipse(cx,cy,spread*.11,spread*.045,theta,0,7);ctx.fill();
                    for(let n=0;n<5;n++)bloom(cx+(rng()-.5)*spread*.28,cy+(rng()-.5)*spread*.24,1+w*(.002+depth*.0036)*rng(),.55+depth*.42);
                }
            }
        }
        for(let i=0;i<38;i++){
            const yy=h*(.49+rng()*.49), xx=w*(.13+rng()*.74);
            ctx.fillStyle=i%3?lilac[i%lilac.length]:'#fff3d8';ctx.globalAlpha=.4+rng()*.4;
            ctx.beginPath();ctx.ellipse(xx,yy,.8+rng()*w*.004,1.4,rng()*6,0,7);ctx.fill();
        }
        ctx.restore();
    }
    function draw(idea, bitmap, style, format) {
        const [w,h,type] = formats[format], [base,ink,accent,label] = styles[style];
        canvas.width=w; canvas.height=h;
        const ctx = canvas.getContext('2d');
        const kind=themes.find(([pattern])=>pattern.test(idea))?.[1];
        const illustrated=kind==='blossom' && !bitmap;
        if (format === 'badge') {
            ctx.beginPath(); ctx.arc(w/2,h/2,w*.48,0,2*Math.PI); ctx.clip();
            const enamel=ctx.createRadialGradient(w*.36,h*.23,w*.1,w*.5,h*.5,w*.5);
            enamel.addColorStop(0,'#fff6d4'); enamel.addColorStop(.52,base); enamel.addColorStop(1,ink);
            ctx.fillStyle=enamel;
        } else {
            const paper=ctx.createLinearGradient(0,0,w,h);
            paper.addColorStop(0,base); paper.addColorStop(1,style==='tech'?'#1b3452':'#fff7e5');
            ctx.fillStyle=paper;
        }
        ctx.fillRect(0,0,w,h);
        grain(ctx,w,h,seeded(idea+style+format));
        ctx.strokeStyle=accent; ctx.lineWidth=3;
        if (format === 'badge') {
            ctx.beginPath(); ctx.arc(w/2,h/2,w*.455,0,2*Math.PI); ctx.lineWidth=9;ctx.stroke();
            ctx.strokeStyle='#fff4c9a8';ctx.lineWidth=2;ctx.beginPath();ctx.arc(w/2,h/2,w*.465,Math.PI,Math.PI*1.86);ctx.stroke();
        } else {
            ctx.strokeRect(w*.039,h*.048,w*.922,h*.905);
            ctx.lineWidth=1;ctx.strokeRect(w*.045,h*.057,w*.91,h*.887);
        }
        const aw=w*(format==='card'?.89:.74), ah=h*(format==='card'?.55:.49), ax=(w-aw)/2, ay=h*(format==='card'?.1:.12);
        if (bitmap) {
            const ratio=Math.max(aw/bitmap.width,ah/bitmap.height), bw=aw/ratio,bh=ah/ratio;
            ctx.filter=style==='poster'?'sepia(.55) contrast(1.14)':style==='ink'?'saturate(.65)':style==='tech'?'saturate(.7) contrast(1.2)':'sepia(.3)';
            ctx.drawImage(bitmap,(bitmap.width-bw)/2,(bitmap.height-bh)/2,bw,bh,ax,ay,aw,ah);
            ctx.filter='none'; ctx.globalAlpha=.07; ctx.fillStyle=accent; ctx.fillRect(ax,ay,aw,ah); ctx.globalAlpha=1;
        } else if (illustrated) {
            blossomArt(ctx,ax,ay,aw,ah,idea,style);
        } else {
            ctx.fillStyle=ctx.strokeStyle=accent;
            drawMotif(ctx,kind,w/2,h*.36,Math.min(aw*.48,ah*.58),1.1);
        }
        if (bitmap || illustrated) {
            ctx.strokeStyle=accent; ctx.lineWidth=2; ctx.strokeRect(ax,ay,aw,ah);
            ctx.strokeStyle=ink; ctx.lineWidth=1;
            for (const [left,right] of [[.14,.25],[.75,.86]]) { ctx.beginPath();ctx.moveTo(w*left,h*.752);ctx.lineTo(w*right,h*.752);ctx.stroke(); }
        }
        ctx.fillStyle=ink; ctx.textAlign='center';
        const chars=Array.from(idea || '昆仑集'), rowSize=format==='bookmark'?10:15;
        ctx.font=`600 ${Math.round(w*(format==='bookmark'?.077:.049))}px ${style==='tech'?'sans-serif':'"Noto Serif SC", SimSun, serif'}`;
        for(let i=0;i<Math.min(chars.length,rowSize*2);i+=rowSize) {
            const line=chars.slice(i,i+rowSize).join('')+(i+rowSize===rowSize*2&&chars.length>rowSize*2?'…':'');
            ctx.fillText(line,w/2,h*(.755+i/rowSize*.062),w*.72);
        }
        ctx.font=`${Math.round(w*.025)}px sans-serif`;
        ctx.fillText('昆仑集  /  '+label+' · '+type,w/2,h*.887,w*.74);
        canvas.hidden=download.hidden=false;
        status.textContent=`LuLu 已生成「${label}」${type}概念图。`;
    }
    try {
        const suggested = sessionStorage.getItem('kunlun-design-idea');
        if (suggested) byId('idea').value = suggested;
        sessionStorage.removeItem('kunlun-design-idea');
    } catch { /* Storage is optional. */ }
    form.addEventListener('submit',async e=>{
        e.preventDefault();
        const idea=byId('idea').value.trim(), file=byId('file').files[0], button=form.querySelector('button');
        if (!idea && !file) { status.textContent='先写一句创意，或选择一张参考图片。'; byId('idea').focus(); return; }
        if (file && (!['image/png','image/jpeg','image/webp'].includes(file.type) || file.size>8*1024*1024)) {
            status.textContent='请选择 8 MB 以内的 PNG、JPEG 或 WebP 图片。'; return;
        }
        let bitmap;
        button.disabled=true;
        try { if(file) bitmap=await createImageBitmap(file); draw(idea,bitmap,byId('style').value,byId('format').value); }
        catch { status.textContent='图片暂时无法读取，请换一张再试。'; }
        finally { bitmap?.close(); button.disabled=false; }
    });
    download.addEventListener('click',()=>canvas.toBlob(blob=>{
        if(!blob) return;
        const url=URL.createObjectURL(blob), a=document.createElement('a'); a.href=url; a.download='昆仑集-LuLu-文创设计.png'; a.click();
        setTimeout(()=>URL.revokeObjectURL(url),5000);
    },'image/png'));
})();
