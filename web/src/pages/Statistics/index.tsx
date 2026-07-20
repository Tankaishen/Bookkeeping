import { useEffect, useState, useCallback } from 'react';
import { Row, Col, DatePicker, Spin, Card, Empty } from 'antd';
import dayjs from 'dayjs';
import type { Dayjs } from 'dayjs';
import { useLedgerStore } from '../../stores/ledger';
import {
  getSummary,
  getByCategory,
  getTrend,
  getCompare,
  getTop,
} from '../../api/statistics';
import type {
  SummaryResponse,
  CategoryStat,
  TrendPoint,
  ComparePoint,
  TopItem,
} from '../../types';
import SummaryCards from './components/SummaryCards';
import CategoryPie from './components/CategoryPie';
import TrendLine from './components/TrendLine';
import CompareBar from './components/CompareBar';
import TopRank from './components/TopRank';

const { RangePicker } = DatePicker;

const Statistics = () => {
  const currentLedger = useLedgerStore((state) => state.currentLedger);

  const [dateRange, setDateRange] = useState<[Dayjs, Dayjs]>([
    dayjs().startOf('month'),
    dayjs().endOf('month'),
  ]);
  const [granularity, setGranularity] = useState('day');
  const [topLevel, setTopLevel] = useState(1);
  const [categoryLevel, setCategoryLevel] = useState(1);
  const [loading, setLoading] = useState(false);

  const [summary, setSummary] = useState<SummaryResponse | null>(null);
  const [categoryData, setCategoryData] = useState<CategoryStat[]>([]);
  const [trendData, setTrendData] = useState<TrendPoint[]>([]);
  const [compareData, setCompareData] = useState<ComparePoint[]>([]);
  const [topData, setTopData] = useState<TopItem[]>([]);

  const fetchData = useCallback(async () => {
    if (!currentLedger) return;

    setLoading(true);
    const params = {
      start: dateRange[0].format('YYYY-MM-DD'),
      end: dateRange[1].format('YYYY-MM-DD'),
    };

    try {
      const [summaryRes, categoryRes, trendRes, compareRes, topRes] =
        await Promise.all([
          getSummary(currentLedger.id, params),
          getByCategory(currentLedger.id, { ...params, type: 'expense', level: categoryLevel }),
          getTrend(currentLedger.id, { ...params, granularity }),
          getCompare(currentLedger.id, params),
          getTop(currentLedger.id, { ...params, type: 'expense', level: topLevel, limit: 10 }),
        ]);

      setSummary(summaryRes.data.data);
      setCategoryData(categoryRes.data.data || []);
      setTrendData(trendRes.data.data || []);
      setCompareData(compareRes.data.data || []);
      setTopData(topRes.data.data || []);
    } catch {
      // silently handle errors
    } finally {
      setLoading(false);
    }
  }, [currentLedger, dateRange, granularity, topLevel, categoryLevel]);

  useEffect(() => {
    fetchData();
  }, [fetchData]);

  if (!currentLedger) {
    return (
      <Empty description="请先选择或创建一个账本" />
    );
  }

  return (
    <Spin spinning={loading}>
      <div style={{ marginBottom: 16 }}>
        <RangePicker
          value={dateRange}
          onChange={(dates) => {
            if (dates && dates[0] && dates[1]) {
              setDateRange([dates[0], dates[1]]);
            }
          }}
          allowClear={false}
        />
      </div>

      <Row gutter={[16, 16]}>
        <Col span={24}>
          <SummaryCards data={summary} />
        </Col>

        <Col span={12}>
          <Card title="分类统计">
            <CategoryPie data={categoryData} level={categoryLevel} onLevelChange={setCategoryLevel} />
          </Card>
        </Col>

        <Col span={12}>
          <Card title="趋势分析">
            <TrendLine
              data={trendData}
              granularity={granularity}
              onGranularityChange={setGranularity}
            />
          </Card>
        </Col>

        <Col span={12}>
          <Card title="月度对比">
            <CompareBar data={compareData} />
          </Card>
        </Col>

        <Col span={12}>
          <Card title="支出排行">
            <TopRank data={topData} level={topLevel} onLevelChange={setTopLevel} />
          </Card>
        </Col>
      </Row>
    </Spin>
  );
};

export default Statistics;
