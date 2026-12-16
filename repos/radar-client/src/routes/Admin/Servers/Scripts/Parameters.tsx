import { Parameter } from './Parameter';
import { shallowEqual } from 'react-redux';
import { useAppSelector } from '../../../../hooks/useSelector';

/**
 * The list of parameters to display for a script
 * or an informative message if there aren't any
 */
export const Parameters = () => {
  const parameters = useAppSelector(
    state => state.scripts.scripts.find(s => s.Name === state.scripts.scriptName)?.Parameters ?? [],
    shallowEqual,
  );
  if (!parameters.length) {
    return (
      <div className="text-primary" style={{ marginBottom: 20 }}>
        <p>There are no available parameters for this script.</p>
        Click <em>OK</em> to execute it.
      </div>
    );
  } else {
    return (
      <div>
        <div className="text-primary" style={{ marginBottom: 20 }}>
          Please provide values for the script parameters:
        </div>
        {parameters.map(p => (
          <Parameter key={p}>{p}</Parameter>
        ))}
      </div>
    );
  }
};
