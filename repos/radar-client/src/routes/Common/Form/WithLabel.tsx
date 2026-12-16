import { Col, Form, Row } from 'react-bootstrap';
import { CSSProperties, ReactNode } from 'react';
import { HelpText } from './HelpText';
import { ShowIf } from '../../Utility/Show';
import { WithHover } from '../../Utility/WithHover';

export type LabelHelp = {
  content: ReactNode;
  style: CSSProperties;
};

export type ControlHelp = ReactNode | LabelHelp;

type WithLabelProps = {
  children: ReactNode;
  name?: string;
  help?: ControlHelp;
};

/**
 * Wrapper for including a responsive label
 *
 * @param props The component props
 * @param props.name A text to display as a label
 * @param props.help A help message to display when the label is hovered
 * @param props.children The children elements to wrap
 */
export const WithLabel = ({ name, help, children }: WithLabelProps) => {
  if (name) {
    const id = name.replace(/\s/g, '_').toLowerCase();
    return (
      <Form.Group>
        <Row>
          <Col md={4} style={{ display: 'flex' }}>
            <ShowIf value={Boolean(help)}>
              <span style={{ padding: 7, marginLeft: -7 }}>
                <WithHover style={{ top: 30, left: 28, ...(help as LabelHelp)?.style }}>
                  <HelpText value={help} />
                </WithHover>
              </span>
            </ShowIf>
            <Form.Label
              htmlFor={id}
              style={{
                padding: '7px 7px 7px 0',
                margin: 0,
              }}
            >
              {name}
            </Form.Label>
          </Col>
          <Col md={8} style={{ display: 'flex' }}>
            {children}
          </Col>
        </Row>
      </Form.Group>
    );
  } else {
    return (
      <Form.Group>
        <Row>
          <Col md={{ span: 8, offset: 4 }} style={{ display: 'flex' }}>
            {children}
          </Col>
        </Row>
      </Form.Group>
    );
  }
};
