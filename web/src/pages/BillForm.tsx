import { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import {
  Form,
  Radio,
  InputNumber,
  Select,
  Cascader,
  DatePicker,
  Input,
  Upload,
  Button,
  Space,
  message,
  Spin,
  Typography,
} from 'antd';
import { InboxOutlined } from '@ant-design/icons';
import type { UploadFile } from 'antd/es/upload';
import dayjs from 'dayjs';
import { useLedgerStore } from '../stores/ledger';
import { createBill, getBill, updateBill, uploadAttachment, deleteAttachment } from '../api/bill';
import { getCategoryTree } from '../api/category';
import type { Category } from '../types';

const { TextArea } = Input;
const { Dragger } = Upload;
const { Text } = Typography;

interface CascaderOption {
  value: number;
  label: string;
  children?: CascaderOption[];
}

function buildCascaderOptions(categories: Category[]): CascaderOption[] {
  return categories.map((cat) => ({
    value: cat.id,
    label: cat.name,
    children: cat.children && cat.children.length > 0 ? buildCascaderOptions(cat.children) : undefined,
  }));
}

const BillForm = () => {
  const navigate = useNavigate();
  const { id } = useParams<{ id: string }>();
  const currentLedger = useLedgerStore((s) => s.currentLedger);
  const [form] = Form.useForm();

  const isEdit = Boolean(id);
  const [loading, setLoading] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [billType, setBillType] = useState<string>('expense');
  const [categoryOptions, setCategoryOptions] = useState<CascaderOption[]>([]);
  const [version, setVersion] = useState(0);
  const [fileList, setFileList] = useState<UploadFile[]>([]);
  const [originalAttachIds, setOriginalAttachIds] = useState<number[]>([]);

  // Load category tree when type changes
  useEffect(() => {
    if (!currentLedger) return;
    if (billType === 'transfer') {
      setCategoryOptions([]);
      return;
    }
    getCategoryTree(currentLedger.id, billType)
      .then(({ data }) => {
        setCategoryOptions(buildCascaderOptions(data.data || []));
      })
      .catch(() => {
        setCategoryOptions([]);
      });
  }, [currentLedger, billType]);

  // Load bill data in edit mode
  useEffect(() => {
    if (!isEdit || !currentLedger || !id) return;
    setLoading(true);
    getBill(currentLedger.id, Number(id))
      .then(({ data }) => {
        const bill = data.data;
        setVersion(bill.version);
        setBillType(bill.type);
        form.setFieldsValue({
          type: bill.type,
          amount: bill.amount,
          currency: bill.currency,
          category_id: bill.category_id ? [bill.category_id] : undefined,
          bill_date: dayjs(bill.bill_date),
          note: bill.note,
          from_account: bill.transfer?.from_account,
          to_account: bill.transfer?.to_account,
          exchange_rate: bill.transfer?.exchange_rate,
        });
        if (bill.attachments && bill.attachments.length > 0) {
          setOriginalAttachIds(bill.attachments.map((att) => att.id));
          setFileList(
            bill.attachments.map((att) => ({
              uid: String(att.id),
              name: att.file_name,
              status: 'done' as const,
              url: att.file_url,
            }))
          );
        }
      })
      .catch(() => {
        message.error('加载账单失败');
      })
      .finally(() => {
        setLoading(false);
      });
  }, [isEdit, currentLedger, id, form]);

  const handleSubmit = async (values: Record<string, unknown>) => {
    if (!currentLedger) return;
    setSubmitting(true);
    try {
      const categoryArr = values.category_id as number[] | undefined;
      const categoryId: number | null =
        Array.isArray(categoryArr) && categoryArr.length > 0
          ? categoryArr[categoryArr.length - 1]
          : null;

      const payload = {
        type: values.type as string,
        amount: values.amount as number,
        currency: values.currency as string,
        category_id: categoryId,
        note: (values.note as string) || '',
        bill_date: (values.bill_date as dayjs.Dayjs).format('YYYY-MM-DD'),
        ...(values.type === 'transfer'
          ? {
              from_account: values.from_account as string,
              to_account: values.to_account as string,
              exchange_rate: values.exchange_rate as number,
            }
          : {}),
      };

      let billId: number;
      if (isEdit && id) {
        await updateBill(currentLedger.id, Number(id), { ...payload, version });
        billId = Number(id);

        // Delete attachments that were removed during editing
        const remainingIds = fileList
          .map((f) => Number(f.uid))
          .filter((uid) => !isNaN(uid));
        const removedIds = originalAttachIds.filter((oid) => !remainingIds.includes(oid));
        for (const attachId of removedIds) {
          await deleteAttachment(currentLedger.id, billId, attachId);
        }

        message.success('更新成功');
      } else {
        const { data } = await createBill(currentLedger.id, payload);
        billId = data.data.id;
        message.success('创建成功');
      }

      // Upload attachments for new bills
      const pendingFiles = fileList.filter((f) => f.originFileObj);
      for (const file of pendingFiles) {
        if (file.originFileObj) {
          await uploadAttachment(currentLedger.id, billId, file.originFileObj as File);
        }
      }

      navigate('/bills');
    } catch {
      message.error(isEdit ? '更新失败' : '创建失败');
    } finally {
      setSubmitting(false);
    }
  };

  if (!currentLedger) {
    return (
      <div style={{ textAlign: 'center', padding: 80 }}>
        <Text type="secondary">请先选择或创建一个账本</Text>
      </div>
    );
  }

  if (loading) {
    return (
      <div style={{ textAlign: 'center', padding: 80 }}>
        <Spin size="large" />
      </div>
    );
  }

  return (
    <div style={{ maxWidth: 640, margin: '0 auto' }}>
      <Typography.Title level={4}>{isEdit ? '编辑账单' : '新建账单'}</Typography.Title>
      <Form
        form={form}
        layout="vertical"
        initialValues={{
          type: 'expense',
          currency: 'CNY',
          bill_date: dayjs(),
        }}
        onFinish={handleSubmit}
      >
        <Form.Item name="type" label="类型" rules={[{ required: true, message: '请选择类型' }]}>
          <Radio.Group
            onChange={(e) => {
              setBillType(e.target.value);
              form.setFieldValue('category_id', undefined);
            }}
          >
            <Radio.Button value="income">收入</Radio.Button>
            <Radio.Button value="expense">支出</Radio.Button>
            <Radio.Button value="transfer">转账</Radio.Button>
          </Radio.Group>
        </Form.Item>

        <Form.Item name="amount" label="金额" rules={[{ required: true, message: '请输入金额' }]}>
          <InputNumber min={0.01} precision={2} style={{ width: '100%' }} placeholder="0.00" />
        </Form.Item>

        <Form.Item name="currency" label="币种" rules={[{ required: true, message: '请选择币种' }]}>
          <Select
            options={[
              { label: 'CNY', value: 'CNY' },
              { label: 'USD', value: 'USD' },
              { label: 'EUR', value: 'EUR' },
              { label: 'GBP', value: 'GBP' },
              { label: 'JPY', value: 'JPY' },
            ]}
          />
        </Form.Item>

        {billType !== 'transfer' && (
          <Form.Item name="category_id" label="分类">
            <Cascader options={categoryOptions} placeholder="选择分类" changeOnSelect />
          </Form.Item>
        )}

        <Form.Item name="bill_date" label="日期" rules={[{ required: true, message: '请选择日期' }]}>
          <DatePicker style={{ width: '100%' }} />
        </Form.Item>

        <Form.Item name="note" label="备注">
          <TextArea maxLength={500} rows={3} placeholder="备注信息（最多500字）" showCount />
        </Form.Item>

        {billType === 'transfer' && (
          <>
            <Form.Item name="from_account" label="转出账户" rules={[{ required: true, message: '请输入转出账户' }]}>
              <Input placeholder="如：招商银行" />
            </Form.Item>
            <Form.Item name="to_account" label="转入账户" rules={[{ required: true, message: '请输入转入账户' }]}>
              <Input placeholder="如：支付宝" />
            </Form.Item>
            <Form.Item name="exchange_rate" label="汇率">
              <InputNumber min={0} precision={6} style={{ width: '100%' }} placeholder="1.000000" />
            </Form.Item>
          </>
        )}

        <Form.Item label="附件">
          <Dragger
            multiple
            accept="image/*"
            listType="picture"
            fileList={fileList}
            beforeUpload={() => false}
            onChange={({ fileList: newList }) => setFileList(newList)}
          >
            <p className="ant-upload-drag-icon">
              <InboxOutlined />
            </p>
            <p className="ant-upload-text">点击或拖拽图片到此区域上传</p>
          </Dragger>
        </Form.Item>

        <Form.Item>
          <Space>
            <Button type="primary" htmlType="submit" loading={submitting}>
              {isEdit ? '保存' : '创建'}
            </Button>
            <Button onClick={() => navigate('/bills')}>取消</Button>
          </Space>
        </Form.Item>
      </Form>
    </div>
  );
};

export default BillForm;
