BEGIN;
SELECT owner_id,active_bytes,reserved_bytes FROM account_storage_usage WHERE owner_id='fluxio' FOR UPDATE;
WITH removed AS (
 UPDATE stored_file SET state='DELETED',deleted_at=now()
 WHERE owner_id='fluxio' AND state='ACTIVE' AND id IN ('dd956103-60b7-4340-807a-7465b6abc264','afae43d7-d2de-413a-9cb0-a557d640889d','e3ec9111-4668-447b-8b20-4ed20c62db00','19bb5b73-d193-4a54-a759-2088560de9c6','7dc85ec6-d399-4608-a7eb-a1b3bea2e56b')
 RETURNING size_bytes
)
UPDATE account_storage_usage SET active_bytes=active_bytes-(SELECT coalesce(sum(size_bytes),0) FROM removed),version=version+1,updated_at=now() WHERE owner_id='fluxio';
SELECT owner_id,active_bytes,reserved_bytes,(SELECT sum(size_bytes) FROM stored_file WHERE owner_id='fluxio' AND state='ACTIVE') AS catalog_bytes FROM account_storage_usage WHERE owner_id='fluxio';
COMMIT;
