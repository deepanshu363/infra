import { FormControl } from 'react-bootstrap';
import { SET_PARAMETER_VALUE } from '../../../redux/slices/buildNow';
import { StringParameterProps } from '../../Common/Parameters/types';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

/**
 * Displays a form control for a string job parameter
 *
 * @param props The component props
 * @param props.parameter The parameter to display
 */
export const StringControl = ({ parameter }: StringParameterProps) => {
  const dispatch = useDispatch();
  const value = useAppSelector(state => state.buildNow.parameters[parameter.name]);
  return (
    <FormControl
      id={`parameter-${parameter.name}`}
      value={value}
      onChange={e =>
        dispatch(
          SET_PARAMETER_VALUE({ Key: parameter.name, Value: (e.target as HTMLInputElement).value }),
        )
      }
    />
  );
};
