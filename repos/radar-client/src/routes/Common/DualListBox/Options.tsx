import { ChangeEventHandler, useEffect, useRef } from 'react';
import { Form } from 'react-bootstrap';
import { Message } from '../Message';
import { ReduxPair } from '../../types';
import { RootState } from '../../../redux/store';
import { shallowEqual, useDispatch } from 'react-redux';
import { ShowIf, ShowUnless } from '../../Utility/Show';
import { useAppSelector } from '../../../hooks/useSelector';

export type OptionsSelectors = {
  available: (state: RootState) => string[];
  active: (state: RootState) => string[];
};

type OptionsProps = {
  options: OptionsSelectors;
  filter: ReduxPair<string>;
  name: keyof OptionsSelectors;
  select: ReduxPair<string[]>;
};

export const Options = ({ options, filter, name, select }: OptionsProps) => {
  const dispatch = useDispatch();
  const _filter = useAppSelector(filter.selector);
  const _options = useAppSelector(options[name], shallowEqual)
    .filter(o => o.toLowerCase().indexOf(_filter.toLowerCase()) > -1)
    .sort((a, b) => a.localeCompare(b))
    .map(o => <option key={o}>{o}</option>);
  const onChange: ChangeEventHandler<HTMLSelectElement> = e => {
    dispatch(select.action([...e.target.options].filter(o => o.selected).map(o => o.value)));
  };
  const ref = useRef<HTMLSelectElement>(null);
  const selected = useAppSelector(select.selector, shallowEqual);
  useEffect(() => {
    if (ref.current && selected.length === 0) {
      ref.current.value = '';
    }
  }, [selected.length]);
  return (
    <div data-testid={name} style={{ display: 'flex', flexGrow: 1, width: '100%' }}>
      <div style={{ display: 'flex', flexGrow: 1, flexDirection: 'column' }}>
        <Form.Control
          onChange={e => dispatch(filter.action(e.target.value))}
          placeholder={`Filter ${name} items…`}
          style={{ marginBottom: 5 }}
        />
        <ShowIf value={Boolean(_options.length)}>
          <Form.Select ref={ref} multiple onChange={onChange} style={{ flexGrow: 1 }}>
            {_options}
          </Form.Select>
        </ShowIf>
        <ShowUnless value={Boolean(_options.length)}>
          <Message variant="info" style={{ paddingLeft: 10, paddingRight: 10 }}>
            The are no items to display.
          </Message>
        </ShowUnless>
      </div>
    </div>
  );
};
