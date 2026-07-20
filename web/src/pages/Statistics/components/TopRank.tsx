import ReactECharts from 'echarts-for-react';
import { Segmented, Empty } from 'antd';
import type { TopItem } from '../../../types';

interface TopRankProps {
  data: TopItem[] | null;
  level: number;
  onLevelChange: (level: number) => void;
}

const levelOptions = [
  { label: '一级分类', value: 1 },
  { label: '二级分类', value: 2 },
  { label: '三级分类', value: 3 },
];

const TopRank: React.FC<TopRankProps> = ({ data, level, onLevelChange }) => {
  const sorted = [...(data || [])].sort((a, b) => a.total - b.total).slice(-10);

  const option = {
    tooltip: {
      trigger: 'axis' as const,
      axisPointer: {
        type: 'shadow' as const,
      },
    },
    grid: {
      left: '3%',
      right: '10%',
      bottom: '3%',
      containLabel: true,
    },
    xAxis: {
      type: 'value' as const,
    },
    yAxis: {
      type: 'category' as const,
      data: sorted.map((item) => item.category_name),
    },
    series: [
      {
        name: '金额',
        type: 'bar' as const,
        itemStyle: {
          color: '#1890ff',
          borderRadius: [0, 4, 4, 0],
        },
        data: sorted.map((item) => item.total),
      },
    ],
  };

  return (
    <div>
      <div style={{ marginBottom: 12 }}>
        <Segmented
          options={levelOptions}
          value={level}
          onChange={(val) => onLevelChange(val as number)}
          size="small"
        />
      </div>
      {sorted.length > 0 ? (
        <ReactECharts option={option} style={{ height: 300 }} />
      ) : (
        <Empty description="该层级暂无支出数据" style={{ height: 300, paddingTop: 100 }} />
      )}
    </div>
  );
};

export default TopRank;
