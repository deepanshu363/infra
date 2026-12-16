import { Add } from './Add';
import { Join } from '../../../../Utility/Join';
import { NoParameters } from './NoParameters';
import { Parameter } from './Parameter';
import { shallowEqual } from 'react-redux';
import { Spacer } from './Spacer';
import { useAppSelector } from '../../../../../hooks/useSelector';
import { WithLoading } from '../../../../Utility/WithLoading';

export const Parameters = () => {
  const names = useAppSelector(
    state => state.triggers.trigger.Parameters.map(p => p.Key),
    shallowEqual,
  );
  return (
    <WithLoading
      what="parameters"
      selector={state => state.jobs.parameters.fetching}
      error={state => state.jobs.parameters.error}
      style={{ margin: 0 }}
    >
      <NoParameters />
      <Join glue={<Spacer />}>
        {names.map(name => (
          <Parameter key={name} name={name} />
        ))}
      </Join>
      <Add />
    </WithLoading>
  );
};
