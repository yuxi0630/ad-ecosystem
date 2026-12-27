import './detail-view.css';

export function BusinessDialog({ label, title, close, children, className = '', detail = false }) {
  return <div className="overlay">
    <section className={'modal ' + className + (detail ? ' detail-dialog' : '')} role="dialog" aria-modal="true" aria-label={label}>
      <div className="dialog-heading">
        <h2>{title}</h2>
        <button className="dialog-dismiss" type="button" aria-label={detail ? '关闭弹窗' : '关闭'} onClick={close}>×</button>
      </div>
      {detail ? <><div className="detail-dialog-body">{children}</div><div className="detail-dialog-footer"><button type="button" className="secondary" onClick={close}>关闭</button></div></> : children}
    </section>
  </div>;
}
