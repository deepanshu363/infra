import { Action } from '../../../redux/slices/build/types';
import { Badge } from '../../Utility/Badge';
import { MdRemoveCircleOutline, MdCheckCircle, MdError, MdWarning } from 'react-icons/md';

type MilestoneActionsBadgeProps = {
  actions: Action[];
};

/**
 * Show the number of actions for a build milestone
 *
 * @param props Component props
 * @param props.actions The actions array
 */
export const ActionsBadge = ({ actions }: MilestoneActionsBadgeProps) => {
  if (!actions || actions.length < 1) {
    return (
      <Badge type="default">
        <MdRemoveCircleOutline /> 0
      </Badge>
    );
  } else if (actions.some(a => a.Type === 'Error')) {
    return (
      <Badge type="danger">
        <MdError /> {actions.length}
      </Badge>
    );
  } else if (actions.some(a => a.Type === 'Warning')) {
    return (
      <Badge type="warning">
        <MdWarning /> {actions.length}
      </Badge>
    );
  } else {
    return (
      <Badge type="success">
        <MdCheckCircle /> {actions.length}
      </Badge>
    );
  }
};
