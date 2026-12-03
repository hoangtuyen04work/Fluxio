BEGIN;
SELECT owner_id FROM account_storage_usage WHERE owner_id='fluxio' FOR UPDATE;
WITH removed AS (UPDATE stored_file SET state='DELETED',deleted_at=now() WHERE id='a927b8ad-0f67-43fe-8f3f-cb3a7576da27' AND owner_id='fluxio' AND state='ACTIVE' RETURNING size_bytes)
UPDATE account_storage_usage SET active_bytes=active_bytes-(SELECT coalesce(sum(size_bytes),0) FROM removed),version=version+1,updated_at=now() WHERE owner_id='fluxio';
COMMIT;
