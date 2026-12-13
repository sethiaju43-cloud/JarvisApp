#!/usr/bin/env bash
# Gradle chalata hai. Sirf internet/Maven ki dikkat ("429 Too Many Requests" jaisi) se fail ho to 3 baar tak dobara try karta hai.
# Asli code ya test ki galti par turant fail ho jata hai (dobara try nahi karta).
set +e
for i in 1 2 3; do
  gradle "$@" 2>&1 | tee /tmp/gradle-try.log
  rc=${PIPESTATUS[0]}
  if [ "$rc" -eq 0 ]; then exit 0; fi
  if grep -qE "Too Many Requests|Could not resolve|Could not GET|Read timed out|Connection reset|status code 5[0-9][0-9]" /tmp/gradle-try.log; then
    echo "::warning::Internet/Maven ki dikkat (try $i/3). 45 second baad dobara."
    sleep 45
  else
    exit "$rc"
  fi
done
exit 1
