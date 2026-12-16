import { MdHelpOutline } from 'react-icons/md';
import { Message } from '../../Common/Message';
import { useAppSelector } from '../../../hooks/useSelector';
import { WithHover } from '../../Utility/WithHover';
import { WithLabel } from '../../Common/Form/WithLabel';

export const ActionsInfo = () => {
  const milestone = useAppSelector(state =>
    state.build.milestones.data.find(
      m => m.BuildMilestoneName === state.build.milestoneForm.BuildMilestone,
    ),
  );
  if (!milestone || !milestone.Actions.length) {
    return null;
  }
  const actions = milestone.Actions.map(a => (
    <li key={a.Id}>
      <WithHover
        trigger={
          <>
            {a.Name}{' '}
            <span className="text-warning" style={{ cursor: 'help' }}>
              <MdHelpOutline />
            </span>
          </>
        }
        style={{ left: 0, width: 250 }}
      >
        {a.Description}
      </WithHover>
    </li>
  ));
  return (
    <WithLabel>
      <Message variant="info">
        The following actions will be executed after the selected promotion:
        <ul style={{ margin: 0, listStyle: 'none', padding: 15 }}>{actions}</ul>
      </Message>
    </WithLabel>
  );
};
