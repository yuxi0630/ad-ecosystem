import { websiteFields } from "./fields.js";
export default function ApplicationFields({ value, setValue }) {
  return websiteFields.map(([key, label, max]) => (
    <label key={key}>
      {label}
      <input
        required
        maxLength={max}
        type={key === "websiteUrl" ? "url" : "text"}
        placeholder={key === "websiteUrl" ? "https://example.com" : label}
        value={value[key] || ""}
        onChange={(e) => setValue({ ...value, [key]: e.target.value })}
      />
    </label>
  ));
}
