import { ListHeader } from '../../Common/List/ListHeader';
import { Parameter } from './Parameter';
import { shallowEqual } from 'react-redux';
import { ShowIf } from '../../Utility/Show';
import { useAppSelector } from '../../../hooks/useSelector';
import { WithLoading } from '../../Utility/WithLoading';
import { WithName } from './WithName';

/**
 * Displays the list of parameters for a build job
 */
export const Parameters = () => {
  const names = useAppSelector(state => state.jobs.parameters.data.map(p => p.name), shallowEqual);
  return (
    <WithLoading
      what="parameters"
      selector={state => state.jobs.parameters.fetching}
      error={state => state.jobs.parameters.error}
      style={{ margin: 20 }}
    >
      <ShowIf value={state => state.jobs.parameters.data.length === 0}>
        <ListHeader>
          <p>There are no available parameters for your job.</p>
          Click <em>OK</em> to trigger a build.
        </ListHeader>
      </ShowIf>
      <ShowIf value={state => state.jobs.parameters.data.length > 0}>
        <ListHeader style={{ marginBottom: 15 }}>Please provide the parameters:</ListHeader>
        <div style={{ margin: '0 20px' }}>
          {names.map(name => (
            <WithName key={name} name={name}>
              <Parameter key={name} name={name} />
            </WithName>
          ))}
        </div>
      </ShowIf>
    </WithLoading>
  );
};
