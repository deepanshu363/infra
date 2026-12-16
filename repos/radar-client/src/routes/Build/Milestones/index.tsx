import { ConfluenceLink } from '../../Common/ConfluenceLink';
import { Promotions } from './Promotions';
import { UpdateMilestone } from './UpdateMilestone';
import { WithLoading } from '../../Utility/WithLoading';

export const Milestones = () => (
  <WithLoading
    what="promotions"
    selector={state => state.build.promotions.fetching}
    error={state => state.build.promotions.error}
  >
    <Promotions />
    <div style={{ display: 'flex' }}>
      <UpdateMilestone />
    </div>
    <div style={{ textAlign: 'right', margin: '0 15px 20px 15px' }}>
      <ConfluenceLink icon url="MILESTONES">
        View the full list of milestones and their promotion states
      </ConfluenceLink>
    </div>
  </WithLoading>
);
