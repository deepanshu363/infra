import { arrayEqualByProp } from '../../../../../utilities/comparators';
import { Col, Form } from 'react-bootstrap';
import { NameProps } from '../../../../../types/types';
import { REPLACE_PARAMETER } from '../../../../../redux/slices/webhook';
import { useAppSelector } from '../../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

export const Replace = ({ name }: NameProps) => {
  const dispatch = useDispatch();
  const availableParameters = useAppSelector(
    state =>
      state.jobs.parameters.data.filter(
        p => state.webhook.parameters.map(p => p.name).indexOf(p.name) === -1,
      ),
    arrayEqualByProp('name'),
  );
  if (!availableParameters.length) {
    return (
      <Col md={4}>
        <div style={{ padding: '6px 12px', marginBottom: 7 }}>{name}</div>
      </Col>
    );
  }
  return (
    <Col md={4}>
      <Form.Select
        style={{ marginBottom: 5 }}
        onChange={e =>
          dispatch(
            REPLACE_PARAMETER({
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
};
