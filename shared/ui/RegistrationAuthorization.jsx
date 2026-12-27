import './registration-authorization.css';

export default function RegistrationAuthorization() {
  return <label className="registration-authorization">
    <input type="checkbox" name="advertisingAuthorized" required defaultChecked />
    <span>我同意基于账号信息与浏览偏好，获得个性化内容及推广服务。</span>
  </label>;
}
