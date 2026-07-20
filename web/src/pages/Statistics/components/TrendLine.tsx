import ReactECharts from 'echarts-for-react';
import { Radio } from 'antd';
import type { TrendPoint } from '../../../types';

interface TrendLineProps {
  data: TrendPoint[];
  granularity: string;
  onGranularityChange: (value: string) => void;
}

const TrendLine: React.FC<TrendLineProps> = ({ data, granularity, onGranularityChange }) => {
  const option = {
    tooltip: {
      trigger: 'axis' as const,
    },
    legend: {
      data: ['收入', '支出'],
      top: 0,
      left: 'center',
    },
    grid: {
      left: '3%',
      right: '4%',
      bottom: '3%',
      top: 50,
      containLabel: true,
    },
    xAxis: {
      type: 'category' as const,
      boundaryGap: false,
      data: data.map((item) => item.period),
    },
    yAxis: {
      type: 'value' as const,
    },
    series: [
      {
        name: '收入',
        type: 'line' as const,
        smooth: true,
        itemStyle: { color: '#52c41a' },
        lineStyle: { color: '#52c41a' },
        data: data.map((item) => item.income),
      },
      {
        name: '支出',
        type: 'line' as const,
        smooth: true,
        itemStyle: { color: '#ff4d4f' },
        lineStyle: { color: '#ff4d4f' },
        data: data.map((item) => item.expense),
      },
    ],
  };

  return (
    <div>
      <div style={{ marginBottom: 12, textAlign: 'right' }}>
        <Radio.Group
          value={granularity}
          onChange={(e) => onGranularityChange(e.target.value)}
          size="small"
        >
          <Radio.Button value="day">日</Radio.Button>
          <Radio.Button value="week">周</Radio.Button>
          <Radio.Button value="month">月</Radio.Button>
        </Radio.Group>
      </div>
      <ReactECharts option={option} style={{ height: 300 }} />
    </div>
  );
};

export default TrendLine;
