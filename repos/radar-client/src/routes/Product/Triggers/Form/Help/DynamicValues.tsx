import { Highlighted } from '../Parameters/Highlighted';
import { shallowEqual } from 'react-redux';
import { useAppSelector } from '../../../../../hooks/useSelector';

/**
 * Displays the list of available dynamically configured parameters
 */
export const DynamicValues = () => {
  const configs = useAppSelector(state => state.triggers.configs, shallowEqual);
  const mapped = configs.map((config, index) => (
    <li key={index}>
      <Highlighted>%{config}%</Highlighted>
    </li>
  ));
  return (
    <p>
      Currently available dynamically resolved values are:
      <ul>{mapped}</ul>
    </p>
  );
};
