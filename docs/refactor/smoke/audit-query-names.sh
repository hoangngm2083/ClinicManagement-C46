#!/bin/bash
# Query-name collision audit — precondition for the local-segment shortcut (04-…#T1, step 3.0).
#
# With axon.axonserver.shortcut-queries-to-local-handlers=true, AxonServerQueryBus answers a query from the
# local segment whenever THIS service also handles that query name, instead of routing it through Axon Server.
# That is only safe while no query name is handled by two services: otherwise the asking service silently
# starts answering itself. Re-run this whenever a query is added to a contract.
#
# Only contract queries can collide: a query class inside a service's own package cannot be handled elsewhere
# (services never depend on each other, ArchUnit R8). The handler scan over-approximates (it reads any *Query
# token within 3 lines of @QueryHandler), which can only make the audit stricter.
#
# Usage: docs/refactor/smoke/audit-query-names.sh    (exit 1 = do NOT enable the shortcut)
set -u
cd "$(dirname "$0")/../../.." || exit 2
SERVICES="organization-service booking-service clinical-service platform-service"
fail=0

handlers_of() {
    grep -rh -A3 --include=*.java "@QueryHandler" "$1/src/main/java" 2>/dev/null \
        | grep -oE "\b[A-Za-z0-9_]+Query\b" | sort -u
}

echo "== contract queries handled by more than one service =="
for q in $(find . -path "*contract/query/*.java" -not -path "*/target/*" -not -path "*/bin/*" \
           | sed 's|.*/||; s|\.java$||' | sort -u); do
    owners=""
    for s in $SERVICES; do
        handlers_of "$s" | grep -qx "$q" && owners="$owners ${s%%-service}"
    done
    if [ "$(echo $owners | wc -w)" -gt 1 ]; then
        echo "  COLLISION  $q  ->$owners"
        fail=1
    fi
done
[ $fail -eq 0 ] && echo "  (none)"

echo "== explicit query names: the class-name rule does not apply, check these by hand =="
grep -rn --include=*.java "queryName" */src/main/java 2>/dev/null | grep -v "/target/" || echo "  (none)"

echo "== scatterGather / subscriptionQuery: the shortcut changes their semantics =="
grep -rn --include=*.java "scatterGather\|subscriptionQuery" */src/main/java 2>/dev/null \
    | grep -v "/target/" || echo "  (none)"

exit $fail
