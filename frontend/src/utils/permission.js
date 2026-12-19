/**
 * 前端按钮显隐判断，与 docs/requirements.md 4.2 流转规则表一致。
 * 注意：这只是界面体验，真正的权限与状态校验在后端。
 */
export function canDo(action, ticket, user) {
  if (!ticket || !user) return false
  const { status, reporterId, assigneeId } = ticket
  const isDispatcher = user.role === 'DISPATCHER'
  const isReporter = user.role === 'REPORTER' && user.id === reporterId
  const isAssignee = user.role === 'ENGINEER' && user.id === assigneeId

  switch (action) {
    case 'ADOPT':
    case 'REJECT':
      return isDispatcher && status === 'AI_SUGGESTED'
    case 'ASSIGN':
      return isDispatcher && ['SUBMITTED', 'AI_SUGGESTED'].includes(status)
    case 'RECALL':
      return isDispatcher && ['ASSIGNED', 'PROCESSING'].includes(status)
    case 'FORCE_CLOSE':
      return isDispatcher && status !== 'CLOSED'
    case 'ACCEPT':
      return isAssignee && status === 'ASSIGNED'
    case 'SUBMIT_RESULT':
    case 'APPEND_RECORD':
      return isAssignee && status === 'PROCESSING'
    case 'ACCEPTANCE_PASS':
    case 'ACCEPTANCE_REJECT':
      return (isDispatcher || isReporter) && status === 'PROCESSING'
    default:
      return false
  }
}