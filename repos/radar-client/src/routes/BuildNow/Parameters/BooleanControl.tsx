import { BooleanParameterProps } from '../../Common/Parameters/types';
import { SET_PARAMETER_VALUE } from '../../../redux/slices/buildNow';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

/**
 * Displays a form control for a boolean job parameter
 *
 * @param props The component props
 * @param props.parameter The parameter to display
 */
export const BooleanControl = ({ parameter }: BooleanParameterProps) => {
  const dispatch = useDispatch();
  const value = useAppSelector(state => state.buildNow.parameters[parameter.name]);
  return (
    <label>
      <input
        id={`parameter-${parameter.name}`}
        type="checkbox"
        style={{ marginTop: 8 }}
        checked={value === 'true'}
        onChange={e =>
          dispatch(SET_PARAMETER_VALUE({ Key: parameter.name, Value: String(e.target.checked) }))
        }
      />
    </label>
  );
};
