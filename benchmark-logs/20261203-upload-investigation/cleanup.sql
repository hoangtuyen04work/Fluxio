BEGIN;
SELECT owner_id,active_bytes,reserved_bytes FROM account_storage_usage WHERE owner_id='fluxio' FOR UPDATE;
WITH removed AS (
 UPDATE stored_file SET state='DELETED',deleted_at=now()
 WHERE owner_id='fluxio' AND state='ACTIVE' AND id IN ('06918eee-88e6-4738-8f19-7b56eab5f8e6','2e94d92e-d963-4ef5-a4da-ba02947810fc','38564f5a-4ab4-4067-9b87-ab86da2e2a7e','52d1bbd8-412f-4494-8432-a942e69e1ec2')
 RETURNING size_bytes
)
UPDATE account_storage_usage SET active_bytes=active_bytes-(SELECT coalesce(sum(size_bytes),0) FROM removed),version=version+1,updated_at=now() WHERE owner_id='fluxio';
SELECT owner_id,active_bytes,reserved_bytes,(SELECT sum(size_bytes) FROM stored_file WHERE owner_id='fluxio' AND state='ACTIVE') AS catalog_bytes FROM account_storage_usage WHERE owner_id='fluxio';
COMMIT;
