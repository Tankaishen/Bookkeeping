import { Card, Col, Row, Statistic } from 'antd';
import { ArrowUpOutlined, ArrowDownOutlined } from '@ant-design/icons';
import type { SummaryResponse } from '../../../types';

interface SummaryCardsProps {
  data: SummaryResponse | null;
}

const SummaryCards: React.FC<SummaryCardsProps> = ({ data }) => {
  const totalIncome = data?.total_income ?? 0;
  const totalExpense = data?.total_expense ?? 0;
  const balance = data?.balance ?? 0;

  return (
    <Row gutter={16}>
      <Col span={8}>
        <Card>
          <Statistic
            title="总收入"
            value={totalIncome}
            precision={2}
            valueStyle={{ color: '#52c41a' }}
            prefix={<ArrowUpOutlined />}
          />
        </Card>
      </Col>
      <Col span={8}>
        <Card>
          <Statistic
            title="总支出"
            value={totalExpense}
            precision={2}
            valueStyle={{ color: '#ff4d4f' }}
            prefix={<ArrowDownOutlined />}
          />
        </Card>
      </Col>
      <Col span={8}>
        <Card>
          <Statistic
            title="结余"
            value={balance}
            precision={2}
            valueStyle={{ color: '#1890ff' }}
          />
        </Card>
      </Col>
    </Row>
  );
};

export default SummaryCards;
