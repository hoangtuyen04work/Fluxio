BEGIN;
SELECT owner_id,active_bytes,reserved_bytes FROM account_storage_usage WHERE owner_id IN ('fluxio','benchmatrix1130') ORDER BY owner_id FOR UPDATE;
WITH removed AS (
 UPDATE stored_file SET state='DELETED',deleted_at=now()
 WHERE state='ACTIVE' AND id IN ('14e0cd79-c43e-43b6-ad8a-c255dc4c5eb1','d5ab3724-467e-4f04-9f5c-f5f144539122','d69894e9-5f6c-4939-a3c6-6ccc53226fc8','bce74ff4-c683-4a5a-8262-44f678b77421','a72493f4-6c91-4966-a3b5-49669eea9824','0e1fdcb7-36ad-46b1-b7a0-ce93af316432','7372dc4a-9a7c-446e-963a-fd3a7bc5f349')
 RETURNING owner_id,size_bytes
), freed AS (SELECT owner_id,sum(size_bytes) AS bytes FROM removed GROUP BY owner_id)
UPDATE account_storage_usage a SET active_bytes=a.active_bytes-freed.bytes,version=a.version+1,updated_at=now() FROM freed WHERE a.owner_id=freed.owner_id;
SELECT owner_id,active_bytes,reserved_bytes,(SELECT sum(size_bytes) FROM stored_file f WHERE f.owner_id=a.owner_id AND f.state='ACTIVE') AS catalog_bytes FROM account_storage_usage a WHERE owner_id IN ('fluxio','benchmatrix1130');
COMMIT;
