import { DumbTable } from '../Common/DumbTable/DumbTable';
import { Modal } from '../Common/Modal/Modal';
import { TestCase, TestSuite } from '../../redux/slices/build/types';
import { valueClassName } from '../../styles/build';
import { useAppSelector } from '../../hooks/useSelector';

export type TestSuiteModalProps = {
  suite: TestSuite;
};

export const TestSuiteModal = () => {
  const props = useAppSelector(state => state.modals.testSuite);
  if (!props) {
    return null;
  }
  return (
    <Modal margin={0} title={`${props.suite.TestSuiteName} test suite results`}>
      <DumbTable<TestCase>
        data={() => props.suite.TestCaseResults}
        fetching={() => false}
        error={() => ''}
        item="test cases"
        columns={[
          { name: 'Name', selector: row => row.Name },
          {
            name: 'Result',
            selector: row => <div className={valueClassName(row.Result)}>{row.Result}</div>,
          },
        ]}
        marginBottom={0}
      />
    </Modal>
  );
};
