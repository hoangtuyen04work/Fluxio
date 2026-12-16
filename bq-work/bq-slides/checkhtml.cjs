const fs = require('node:fs')
const assert = require('node:assert/strict')
const html=fs.readFileSync('bq-final/Ket-qua.html','utf-8')
let script=html.split('<script>')[1].split('</script>')[0]
const elems={}
function element(){return {style:{},rows:[],append(){},insertRow(){let r=element();this.rows.push(r);return r},replaceChildren(){this.rows=[]},setAttribute(){},add(){}}}
const document={createElement:element,querySelectorAll:()=>[element(),element(),element(),element()],getElementById:id=>(elems[id]??=element())}
const Option=function(label,value){this.label=label;this.value=value}
new Function('document','Option',script)(document,Option)
assert.equal(elems.retry.rows.length,13)
assert.equal(elems.detail.rows.length,13)
async function check(){
const read=(f)=>({size:630,text:()=>fs.readFileSync('bq-final/bq-results/'+f+'-lab.csv','utf8')})
const files=['normal','two','resume','optimized','normal'].map(read)
await elems.upload.onchange({target:{files}})
assert.equal(elems.mine.rows.length,6)
await elems.upload.onchange({target:{files:[{size:10,text:()=> 'bad\nrow'}]}})
assert.equal(elems.mine.rows.length,0)
assert(elems.status.textContent.includes('Không đọc'))
console.log('OK graphs/table rows, CSV import, duplicate run IDs, invalid input')
}
check()
