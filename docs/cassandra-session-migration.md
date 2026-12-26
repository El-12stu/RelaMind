# Legacy Cassandra session data

The main application now writes conversations through Spring AI Session JDBC. It no longer reads from or writes to the old Cassandra `chat_messages` table.

The old application stored only `key`, `timestamp`, `type`, and `context`. Its reader rebuilt `TOOL` rows as empty tool responses, so the original tool name, arguments, and response payload cannot be recovered. Importing those rows as native Spring AI tool events would create false history.

If an old Cassandra container or data volume still exists, export the rows before removing that volume:

```bash
docker exec relamind-cassandra cqlsh \
  -u cassandra -p cassandra \
  -e "COPY relamind.chat_messages (key, timestamp, type, context) TO '/tmp/relamind-chat-messages.csv' WITH HEADER = TRUE;"
docker cp relamind-cassandra:/tmp/relamind-chat-messages.csv ./relamind-chat-messages.csv
```

This export is an archive for review; the current release does not import it into `AI_SESSION` and `AI_SESSION_EVENT`. Keep the CSV and old database volume until you have verified which plain user and assistant messages are worth manually retaining. Do not use `docker compose down -v` while the old Cassandra volume is the only copy of those conversations.

New sessions use the configured `RELAMIND_SESSION_OWNER_ID` as their principal metadata and namespace client conversation IDs. That setting is only a single-user deployment boundary. It does not authenticate a caller or provide multi-user authorization.
