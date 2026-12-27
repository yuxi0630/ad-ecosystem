export const logModules = {
  ADS: '广告管理', MEMBERS: '会员管理', SLOTS: '广告位管理',
  PRODUCTS: '商品管理', CREDENTIALS: '站点凭证', INTEREST: '兴趣档案',
};

export const logActions = {
  ADS: { CREATE: '创建广告', EDIT: '编辑广告', SUBMIT: '提交审核', REVIEW_APPROVED: '通过广告审核', REVIEW_REJECTED: '驳回广告', DELIVERY_ACTIVE: '启动投放', DELIVERY_PAUSED: '暂停投放', DELIVERY_FINISHED: '投放到期结束', DELETE: '删除广告', SITE_WITHDRAW: '撤回广告申请' },
  MEMBERS: { RESUBMIT: '重新提交入驻申请', REVIEW_APPROVED: '通过入驻审核', REVIEW_REJECTED: '驳回入驻申请', MEMBER_ACTIVE: '启用会员', MEMBER_DISABLED: '停用会员', ACCOUNT_ACTIVE: '启用账号', ACCOUNT_DISABLED: '停用账号' },
  SLOTS: { CREATE: '创建广告位', UPDATE_ACTIVE: '更新并启用广告位', UPDATE_DISABLED: '更新并停用广告位', DELETE: '删除广告位' },
  PRODUCTS: { BIND: '关联商品' },
  CREDENTIALS: { ISSUE: '签发站点凭证', ROTATE: '重新生成凭证', REVOKE: '停用站点凭证', AUTHORIZE_CONNECTION: '授权站点连接' },
  INTEREST: { REBUILD: '重新计算兴趣', CLEAR: '清除兴趣档案' },
};

export const allLogActions = {
  ...Object.assign({}, ...Object.values(logActions)),
  CREATE: '创建记录', DELETE: '删除记录', REVIEW_APPROVED: '通过审核', REVIEW_REJECTED: '驳回申请',
};

const targetNames = { ADS: '广告', MEMBERS: '会员', SLOTS: '广告位', PRODUCTS: '商品', CREDENTIALS: '会员', INTEREST: '兴趣档案' };
export const logModuleLabel = module => logModules[module] || module || '其他模块';
export const logActionLabel = row => logActions[row.module]?.[row.action] || row.action || '其他操作';
export const logTargetLabel = row => row.targetId ? `${targetNames[row.module] || '对象'} #${row.targetId}` : '—';
export const logOperatorLabel = row => row.operator || (row.operatorRole === 'SYSTEM' ? '系统自动任务' : '未知人员');
