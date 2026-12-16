import { arrayEqualByProp } from '../../../../../utilities/comparators';
import { Col, Form } from 'react-bootstrap';
import { NameProps } from '../../../../../types/types';
import { REPLACE_TRIGGER_PARAMETER } from '../../../../../redux/slices/triggers';
import { selectAvailableParameters } from '../../../../../redux/slices/triggers/helpers';
import { useAppSelector } from '../../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

/**
 * Displays a dropdown control to replace a parameter with another available one,
 * or the name of the current parameter if no additional parameters are available.
 *
 * @param props The component props
 * @param props.name The name of the target job parameter
 */
export const Replace = ({ name }: NameProps) => {
  const dispatch = useDispatch();
  const availableParameters = useAppSelector(selectAvailableParameters, arrayEqualByProp('name'));
  if (!availableParameters.length) {
    return (
      <Col md={4}>
        <Form.Label style={{ padding: '7px 7px 7px 0', margin: 0 }}>{name}</Form.Label>
      </Col>
    );
  } else {
    return (
      <Col md={4}>
        <Form.Select
          style={{ marginBottom: 5, fontWeight: 'bold' }}
          onChange={e =>
            dispatch(
              REPLACE_TRIGGER_PARAMETER({
                parameter: availableParameters.find(
                  p => p.name === (e.target as HTMLSelectElement).value,
                )!,
                name,
              }),
            )
          }
          value={name}
        >
          <option key={name} value={name}>
            {name}
          </option>
          {availableParameters.map(availableParameter => (
            <option key={availableParameter.name} value={availableParameter.name}>
              {availableParameter.name}
            </option>
          ))}
        </Form.Select>
      </Col>
    );
  }
};
