import startCase from 'lodash/startCase';
import { FormControl } from 'react-bootstrap';
import { SET_PARAMETER_VALUE } from '../../../../redux/slices/scripts';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { WithLabel } from '../../../Common/Form/WithLabel';

type ParameterProps = {
  children: string;
};

/**
 * Displays the form control for a single script parameter
 *
 * @param props The component props
 * @param props.children The name of the script parameter
 */
export const Parameter = ({ children }: ParameterProps) => {
  const dispatch = useDispatch();
  const value = useAppSelector(state => state.scripts.parameters[children] ?? '');
  const id = children.replace(/\s/g, '_').toLowerCase();
  return (
    <WithLabel name={startCase(children)}>
      <FormControl
        id={id}
        onChange={e =>
          dispatch(
            SET_PARAMETER_VALUE({
              Name: children,
              Value: (e.target as HTMLInputElement).value,
            }),
          )
        }
        value={value}
      />
    </WithLabel>
  );
};
