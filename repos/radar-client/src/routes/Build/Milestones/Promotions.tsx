import { ActionsBadge } from './ActionsBadge';
import { DumbTable } from '../../Common/DumbTable/DumbTable';
import { LocalTime } from '../../Utility/LocalTime';
import { Promotion } from '../../../redux/slices/build/types';
import { SHOW_MILESTONE_ACTIONS_MODAL } from '../../../redux/slices/modals';
import { valueClassName } from '../../../styles/build';

export const Promotions = () => (
  <DumbTable<Promotion>
    item="promotions"
    action={row => SHOW_MILESTONE_ACTIONS_MODAL({ actions: row.Actions })}
    data={state => state.build.promotions.data}
    fetching={state => state.build.promotions.fetching}
    error={state => state.build.promotions.error}
    columns={[
      {
        name: 'Milestone',
        selector: row => (
          <div className={valueClassName(row.NewBuildMilestone)}>{row.NewBuildMilestone}</div>
        ),
      },
      { name: 'Timestamp', selector: row => <LocalTime utc={row.Timestamp} /> },
      { name: 'Username', selector: row => row.Username },
      { name: 'Comment', selector: row => row.Comment },
      {
        name: 'Actions',
        selector: row => <ActionsBadge actions={row.Actions} />,
        help: (
          <div>
            <p>
              Certain build milestone promotions trigger the execution of one or more actions in
              Radar. These may include dispatch of email notifications, triggering of downstream
              builds, GitHub tagging or update of build retention status.
            </p>
            <p>The status of the execution of these actions is reported below.</p>
          </div>
        ),
      },
    ]}
  />
);
