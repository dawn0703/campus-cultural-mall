(function () {
    'use strict';
    const api=window.mallApi, page=document.body.dataset.adminPage, message=document.getElementById('message');
    function show(text) { message.textContent=text; }
    async function run(action) { try { await action(); } catch(e) { show(e.message || '操作失败'); } }
    if(page==='verify') document.getElementById('verify').addEventListener('submit',e=>{
        e.preventDefault(); const f=e.currentTarget;
        run(async()=>{ const result=await api.request('/api/v1/admin/pickup/verify',{method:'POST',body:{pickupCode:f.elements.code.value.trim(),confirmPaid:f.elements.paid.checked}}); show('核销结果：'+result.status+'，订单号：'+result.orderNo); f.reset(); });
    });
    if(page==='orders') {
        let currentPage=1; const pageSize=20;
        async function load() {
            const data=await api.request('/api/v1/admin/orders?page='+currentPage+'&size='+pageSize); const list=document.getElementById('orders'); list.replaceChildren();
            if(!data.items.length) show('暂无订单'); else show('共 '+data.total+' 条订单');
            document.getElementById('page-info').textContent='第 '+currentPage+' 页';
            document.getElementById('previous').disabled=currentPage<=1;
            document.getElementById('next').disabled=currentPage*pageSize>=data.total;
            data.items.forEach(order=>{ const li=document.createElement('li'); li.textContent=order.orderNo+' · '+api.statusLabel(order.status)+' · '+order.totalAmount+' '; if(order.status==='PLACED') { const b=document.createElement('button'); b.textContent='确认备货'; b.onclick=()=>run(async()=>{await api.request('/api/v1/admin/orders/'+encodeURIComponent(order.orderNo)+'/ready',{method:'POST'}); await load();}); li.append(b); } if(order.status==='PLACED'||order.status==='READY') { const b=document.createElement('button'); b.textContent='取消订单'; b.onclick=()=>{const reason=prompt('请输入取消原因'); if(reason&&reason.trim()) run(async()=>{await api.request('/api/v1/admin/orders/'+encodeURIComponent(order.orderNo)+'/cancel',{method:'POST',body:{reason:reason.trim()}}); await load();});}; li.append(b); } list.append(li); });
        }
        document.getElementById('refresh').onclick=()=>run(load);
        document.getElementById('previous').onclick=()=>run(async()=>{if(currentPage>1){currentPage--;await load();}});
        document.getElementById('next').onclick=()=>run(async()=>{currentPage++;await load();});
        run(load);
    }
    if(page==='pickup') {
        async function points() { const data=await api.request('/api/v1/admin/pickup-points'); const list=document.getElementById('points'); list.replaceChildren(); const selects=[document.querySelector('#slot-search select[name=point]'),document.querySelector('#slot select[name=point]')]; selects.forEach(s=>{const previous=s.value;s.replaceChildren();data.forEach(p=>{const option=document.createElement('option');option.value=p.id;option.textContent=p.name+' (#'+p.id+')';s.append(option);});if(data.some(p=>String(p.id)===previous))s.value=previous;}); data.forEach(p=>{const li=document.createElement('li'); li.textContent='#'+p.id+' '+p.name+' · '+p.address+' · '+p.status+' '; const edit=document.createElement('button');edit.textContent='编辑';edit.onclick=()=>{const name=prompt('名称',p.name);if(name===null)return;const address=prompt('地址',p.address);if(address===null)return;run(async()=>{await api.request('/api/v1/admin/pickup-points/'+p.id,{method:'PUT',body:{name:name,address:address}});await points();});};li.append(edit); const b=document.createElement('button'); b.textContent=p.status==='ACTIVE'?'停用':'启用'; b.onclick=()=>run(async()=>{await api.request('/api/v1/admin/pickup-points/'+p.id,{method:'PUT',body:{status:p.status==='ACTIVE'?'DISABLED':'ACTIVE'}});await points();});li.append(b);list.append(li);}); }
        async function slots() { const f=document.getElementById('slot-search'); const data=await api.request('/api/v1/admin/pickup-points/'+Number(f.elements.point.value)+'/slots?date='+encodeURIComponent(f.elements.date.value));const list=document.getElementById('slots');list.replaceChildren();data.forEach(s=>{const li=document.createElement('li');li.textContent='#'+s.id+' '+api.formatDate(s.startsAt)+' - '+api.formatDate(s.endsAt)+'，已约 '+s.bookedCount+'/'+s.capacity+'，'+s.status+' ';const b=document.createElement('button');b.textContent='调整';b.onclick=()=>{const form=document.getElementById('slot-update');form.elements.id.value=s.id;form.elements.capacity.value=s.capacity;form.elements.status.value=s.status;form.elements.capacity.focus();};li.append(b);list.append(li);});if(!data.length)show('该日期暂无时段'); }
        document.getElementById('slot-search').onsubmit=e=>{e.preventDefault();run(slots);};
        document.getElementById('point').onsubmit=e=>{e.preventDefault();const f=e.currentTarget;run(async()=>{await api.request('/api/v1/admin/pickup-points',{method:'POST',body:{name:f.elements.name.value,address:f.elements.address.value,openingNote:f.elements.note.value}});f.reset();show('自提点已创建');await points();});};
        document.getElementById('slot').onsubmit=e=>{e.preventDefault();const f=e.currentTarget;run(async()=>{const s=await api.request('/api/v1/admin/pickup-points/'+Number(f.elements.point.value)+'/slots',{method:'POST',body:{startsAt:f.elements.start.value+':00+08:00',endsAt:f.elements.end.value+':00+08:00',capacity:Number(f.elements.capacity.value)}});show('时段已创建，编号：'+s.id);f.reset();});};
        document.getElementById('slot-update').onsubmit=e=>{e.preventDefault();const f=e.currentTarget;run(async()=>{await api.request('/api/v1/admin/pickup-slots/'+Number(f.elements.id.value),{method:'PATCH',body:{capacity:Number(f.elements.capacity.value),status:f.elements.status.value}});show('时段已更新');});};
        run(points);
    }
})();
