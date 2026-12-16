export const ok = (item: string, action = 'updated', plural = false) =>
  plural
    ? `The selected ${item} have been ${action} successfully.`
    : `The selected ${item} has been ${action} successfully.`;

export const oops = (item: string, action = 'updating') =>
  `An error occurred while ${action} the selected ${item}.`;

export const permission = (item: string, actions: string[]) => {
  if (!actions || !actions.length) {
    return '';
  }
  const actionString = [
    actions.slice(0, actions.length - 1).join(', '),
    actions[actions.length - 1],
  ]
    .filter(a => a)
    .join(' or ');
  return `You don't have permission to ${actionString} ${item}.`;
};
