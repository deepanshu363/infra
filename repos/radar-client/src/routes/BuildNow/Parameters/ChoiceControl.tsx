import { ChoiceParameterProps } from '../../Common/Parameters/types';
import { Form } from 'react-bootstrap';
import { SET_PARAMETER_VALUE } from '../../../redux/slices/buildNow';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

/**
 * Displays a form control for a choice job parameter
 *
 * @param props The component props
 * @param props.parameter The parameter to display
 */
export const ChoiceControl = ({ parameter }: ChoiceParameterProps) => {
  const dispatch = useDispatch();
  const value = useAppSelector(state => state.buildNow.parameters[parameter.name]);
  return (
    <Form.Select
      id={`parameter-${parameter.name}`}
      onChange={e =>
        dispatch(
          SET_PARAMETER_VALUE({
            Key: parameter.name,
            Value: (e.target as HTMLSelectElement).value,
          }),
        )
      }
      value={value}
    >
      {parameter.choices.map(choice => (
        <option key={choice} value={choice}>
          {choice}
        </option>
      ))}
    </Form.Select>
  );
};
