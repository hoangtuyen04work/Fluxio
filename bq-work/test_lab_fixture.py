"""Small offline assertions for the emulator fixture. Run from the project root."""
import hashlib
import http.client
import json
import threading
import unittest
from contextlib import closing
from bq_device_fixture import Handler, PART, PART_MIB, ROOT, ThreadingHTTPServer, expected_digest

class LabTest(unittest.TestCase):
    def test_size_table_and_independent_pattern(self):
        self.assertEqual(PART_MIB, {4:1,10:1,36:1,100:4,500:10,1024:16})
        for size, unit in PART_MIB.items():
            self.assertEqual(size % unit, 0)
            count = size // unit
            self.assertLessEqual(count, 96)
            for n in [0,count-1]:
                buf = bytes((i*31+n)&255 for i in range(65536))
                sha = hashlib.sha256()
                for _ in range(16*unit):
                    sha.update(buf)
                self.assertEqual(sha.hexdigest(),expected_digest(n+1,unit*PART))

    def test_wrong_chunk_and_incomplete_completion_are_rejected(self):
        with ThreadingHTTPServer(('127.0.0.1',0),Handler) as server:
            thread=threading.Thread(target=server.serve_forever,daemon=True)
            thread.start()
            def request(path,method,payload,status):
                with closing(http.client.HTTPConnection(*server.server_address,timeout=5)) as client:
                    client.request(method,path,body=payload,headers={'Authorization':'Bearer lab'})
                    response=client.getresponse()
                    self.assertEqual(response.status,status)
                    return json.loads(response.read())
            try:
                response=request(ROOT,'POST',json.dumps(dict(sizeBytes=1024*PART)),200)
                self.assertEqual([response['partCount'],response['partSizeBytes']],[64,16*PART])
                key=response['uploadId']
                request('/part/'+key+'/1','PUT',bytes(16*PART),400)
                request(ROOT+'/'+key+'/complete','POST',b'{"parts":[]}',409)
                request(ROOT+'/'+key,'DELETE',b'',200)
                for size in [0, -1, 5120*PART+1]:
                    request(ROOT,'POST',json.dumps(dict(sizeBytes=size,labPartSizeBytes=PART)),400)
                response=request(ROOT,'POST',json.dumps(dict(sizeBytes=100*PART+3,labPartSizeBytes=PART)),200)
                key=response['uploadId']
                self.assertEqual(response['partCount'],101)
                request('/part/'+key+'/101','PUT',b'xx',400)
                request('/part/'+key+'/101','PUT',b'abc',200)
                parts=request(ROOT+'/'+key+'/parts','GET',None,200)['parts']
                self.assertEqual(parts,[dict(partNumber=101,sizeBytes=3,etag=hashlib.sha256(b'abc').hexdigest())])
                request(ROOT+'/'+key,'DELETE',b'',200)
                # Exercise an automatic size not aligned to MiB and an exact replay of /parts.
                size = 100*PART + 1
                unit = (size+3)//4
                plan=request(ROOT,'POST',json.dumps(dict(sizeBytes=size,labPartSizeBytes=unit)),200)
                self.assertTrue(plan['labDevice'])
                self.assertEqual(plan['partCount'],4)
                key=plan['uploadId']
                signed=[]
                for n in (1,2,3,4):
                    data=bytes([n])*min(unit,size-(n-1)*unit)
                    request('/part/'+key+'/'+str(n),'PUT',data,200)
                    signed.append(dict(partNumber=n,sizeBytes=len(data),etag=hashlib.sha256(data).hexdigest()))
                self.assertEqual(request(ROOT+'/'+key+'/parts','GET',None,200)['parts'],signed)
                request(ROOT+'/'+key+'/complete','POST',json.dumps(dict(parts=signed)),200)
            finally:
                server.shutdown()
                thread.join()

if __name__=='__main__':
    unittest.main()
