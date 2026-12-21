import { toSnakeCase } from "../utils.js";
import { useEffect, useState } from "react";
import { websiteFields } from "../features/members/fields.js";
import { getMember, performMemberAction } from "../api/member.js";
export function useMember(admin, id) {
  const [member, setMember] = useState(null),
    [error, setError] = useState(""),
    [busy, setBusy] = useState(false),
    [reason, setReason] = useState(""),
    [secret, setSecret] = useState(null),
    [notice, setNotice] = useState(""),
    [draft, setDraft] = useState({});

  useEffect(() => {
    let active = true;
    getMember(admin, id)
      .then((m) => {
        if (active) {
          setMember(m);
          setDraft(
            Object.fromEntries(
              websiteFields.map(([key]) => [key, m[toSnakeCase(key)]]),
            ),
          );
        }
      })
      .catch((e) => {
        if (active) setError(e.message);
      });
    return () => {
      active = false;
    };
  }, [admin, id]);
  async function act(suffix, method, body) {
    setBusy(true);
    setError("");
    setNotice("");
    setSecret(null);
    try {
      const result = await performMemberAction(admin, id, suffix, method, body);
      if (result?.apiSecret) setSecret(result);
      setMember(await getMember(admin, id));
      setNotice("操作成功");
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }

  return {
    member,
    error,
    busy,
    reason,
    setReason,
    secret,
    setSecret,
    notice,
    draft,
    setDraft,
    act,
  };
}
