import startCase from 'lodash/startCase';
import { Action } from '../../../../redux/slices/build/types';
import { Build } from './Build';
import { LocalTime } from '../../../Utility/LocalTime';
import { Message } from '../../../Common/Message';
import { Response } from './Response';
import { Table } from 'react-bootstrap';
import { useAppSelector } from '../../../../hooks/useSelector';

/**
 * Creates the table that groups the information inside actions
 */
export const Actions = () => {
  const actions = useAppSelector(state => state.modals.milestoneActions?.actions ?? []);
  if (!actions.length) {
    return (
      <Message variant="info" style={{ margin: 15 }}>
        There are no actions to display.
      </Message>
    );
  } else {
    const rowColor = (type: Action['Type']) => {
      if (type === 'Error') {
        return 'text-danger';
      } else if (type === 'Warning') {
        return 'text-warning';
      } else {
        return 'text-body';
      }
    };
    return (
      <div>
        <Response />
        <Table striped style={{ margin: 0 }}>
          <thead>
            <tr>
              <th style={{ width: 1 }}>Timestamp</th>
              <th style={{ width: 1 }}>Action</th>
              <th style={{ width: 1 }}>Response</th>
              <th>Build</th>
              <th>Message</th>
            </tr>
          </thead>
          <tbody>
            {actions.map((action, index) => (
              <tr key={index}>
                <td className={rowColor(action.Type)}>
                  <LocalTime utc={action.Timestamp} />
                </td>
                <td className={rowColor(action.Type)}>
                  <span style={{ whiteSpace: 'nowrap' }}>{startCase(action.Name)}</span>
                </td>
                <td className={rowColor(action.Type)}>{action.Type}</td>
                <td className={rowColor(action.Type)}>
                  <Build build={action.Build} />
                </td>
                <td className={rowColor(action.Type)}>{action.Message}</td>
              </tr>
            ))}
          </tbody>
        </Table>
      </div>
    );
  }
};
