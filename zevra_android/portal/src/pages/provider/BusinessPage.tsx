import { useCallback, useMemo, useState, type FormEvent } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { providerApi, publicApi } from '../../api/endpoints'
import { ApiError } from '../../api/client'
import type {
  Business,
  BusinessDomain,
  BusinessRequest,
  Category,
  DiningArea,
  DiningTable,
  HourEntry,
  ImageEntry,
  ServiceEntry,
  StaffEntry,
} from '../../api/types'
import { useApiResource } from '../../hooks/useApiResource'
import { categoryLabel, domainLabel, statusLabel } from '../../utils/format'
import {
  ApiErrorDetails,
  ConfirmDialog,
  EmptyState,
  ErrorState,
  FieldError,
  LoadingState,
  PageTitle,
  Panel,
  StatusPill,
} from '../../components/feedback'

const emptyBusiness: BusinessRequest = {
  name: '',
  categoryId: 0,
  description: null,
  phoneNumber: null,
  provinceName: null,
  wardName: null,
  addressDetail: null,
  latitude: null,
  longitude: null,
  avatarUrl: null,
}

const tabs = [
  { id: 'details', label: 'Thông tin' },
  { id: 'images-hours', label: 'Ảnh & giờ mở cửa' },
  { id: 'services-staff', label: 'Dịch vụ & nhân viên' },
  { id: 'dining', label: 'Khu vực & bàn' },
]
const weekdays = ['Thứ Hai', 'Thứ Ba', 'Thứ Tư', 'Thứ Năm', 'Thứ Sáu', 'Thứ Bảy', 'Chủ Nhật']

export function ProviderBusinessPage({ create = false }: { create?: boolean }) {
  const { businessId: routeId } = useParams()
  const businessId = create ? null : Number(routeId)
  const categoriesLoad = useCallback(() => publicApi.categories(), [])
  const {
    data: categories,
    loading: categoriesLoading,
    error: categoriesError,
    reload: reloadCategories,
  } = useApiResource('public-categories', categoriesLoad)
  const loadBusiness = useCallback(async () => {
    if (!businessId || !Number.isInteger(businessId) || businessId < 1) return null
    return providerApi.business(businessId)
  }, [businessId])
  const { data: loadedBusiness, loading, error: loadError, reload } = useApiResource(
    `provider-business:${businessId ?? 'new'}`,
    loadBusiness,
  )

  if (!create && loading) return <LoadingState />
  if (!create && loadError) return <ErrorState error={loadError} onRetry={reload} />
  if (!create && !loadedBusiness) return <ErrorState error={new Error('Không tìm thấy cơ sở hoặc bạn không có quyền truy cập.')} />

  return (
    <BusinessEditor
      key={businessId ?? 'new'}
      create={create}
      initialBusiness={loadedBusiness}
      categories={categories ?? []}
      categoriesLoading={categoriesLoading}
      categoriesError={categoriesError}
      reloadCategories={reloadCategories}
    />
  )
}

interface BusinessEditorProps {
  create: boolean
  initialBusiness: Business | null
  categories: Category[]
  categoriesLoading: boolean
  categoriesError: unknown
  reloadCategories: () => void
}

function BusinessEditor({
  create,
  initialBusiness,
  categories,
  categoriesLoading,
  categoriesError,
  reloadCategories,
}: BusinessEditorProps) {
  const navigate = useNavigate()
  const businessId = initialBusiness?.id ?? null
  const [business, setBusiness] = useState<Business | null>(initialBusiness)
  const [form, setForm] = useState<BusinessRequest>(() => initialBusiness ? toBusinessRequest(initialBusiness) : emptyBusiness)
  const [domain, setDomain] = useState<BusinessDomain>(initialBusiness?.domain ?? 'BEAUTY')
  const [error, setError] = useState<unknown>(null)
  const [busy, setBusy] = useState(false)
  const [tab, setTab] = useState('details')
  const [confirm, setConfirm] = useState<'submit' | 'active' | null>(null)
  const [notice, setNotice] = useState('')
  const matchingCategories = useMemo(
    () => categories.filter((category) => category.domain === domain),
    [categories, domain],
  )

  async function saveBusiness(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError(null)
    if (!form.categoryId || !matchingCategories.some((category) => category.id === form.categoryId)) {
      setError(new ApiError('Vui lòng chọn danh mục phù hợp với loại hình.', 400, 'VALIDATION_ERROR', { categoryId: 'Hãy chọn danh mục.' }))
      return
    }
    setBusy(true)
    try {
      const request: BusinessRequest = {
        ...form,
        name: form.name.trim(),
        description: form.description?.trim() || null,
        phoneNumber: form.phoneNumber?.trim() || null,
        provinceName: form.provinceName?.trim() || null,
        wardName: form.wardName?.trim() || null,
        addressDetail: form.addressDetail?.trim() || null,
        avatarUrl: form.avatarUrl?.trim() || null,
      }
      const saved = businessId
        ? await providerApi.updateBusiness(businessId, request)
        : await providerApi.createBusiness(request)
      setBusiness(saved)
      setNotice('Đã lưu thông tin cơ sở.')
      if (create) navigate(`/provider/businesses/${saved.id}`, { replace: true })
    } catch (requestError) {
      setError(requestError)
    } finally {
      setBusy(false)
    }
  }

  async function runConfirmedAction() {
    if (!business || !confirm || busy) return
    setBusy(true)
    setError(null)
    try {
      const updated = confirm === 'submit'
        ? await providerApi.submitBusiness(business.id)
        : await providerApi.setBusinessActive(business.id, !business.isActive)
      setBusiness(updated)
      setConfirm(null)
      setNotice(confirm === 'submit' ? 'Đã gửi hồ sơ để xét duyệt.' : `Đã ${updated.isActive ? 'bật' : 'tắt'} trạng thái hoạt động.`)
    } catch (requestError) {
      setError(requestError)
    } finally {
      setBusy(false)
    }
  }

  return (
    <>
      <PageTitle
        title={create ? 'Thêm cơ sở' : business?.name || 'Quản lý cơ sở'}
        description={create ? 'Nhập thông tin thật của cơ sở. Hồ sơ sẽ ở trạng thái bản nháp cho đến khi gửi xét duyệt.' : 'Thông tin chỉ cập nhật cho cơ sở thuộc tài khoản Đối tác đang đăng nhập.'}
        action={<Link className="button button-light" to="/provider">Quay lại danh sách</Link>}
      />
      {business && <div className="business-summary">
        <StatusPill status={business.status.toLowerCase()} label={statusLabel(business.status)} />
        <span>{domainLabel(business.domain)} · {business.isActive ? 'Đang hoạt động' : 'Đang tắt'}</span>
      </div>}
      {notice && <div className="alert alert-success" role="status">{notice}<button className="button button-light" onClick={() => setNotice('')}>Đóng</button></div>}
      {Boolean(error) && <><ErrorState error={error} /><ApiErrorDetails error={error} /></>}
      {categoriesLoading && !categories && <LoadingState label="Đang tải danh mục..." />}
      {Boolean(categoriesError) && <ErrorState error={categoriesError} onRetry={reloadCategories} />}
      {categories && categories.length === 0 && <EmptyState>Backend chưa cấu hình danh mục. Không thể lưu cơ sở cho đến khi có danh mục hợp lệ.</EmptyState>}
      <Panel title="Hồ sơ cơ sở">
        <form className="form-stack" onSubmit={(event) => void saveBusiness(event)}>
          <div className="form-grid">
            <label>Tên cơ sở
              <input required maxLength={200} value={form.name} onChange={(event) => setForm({ ...form, name: event.target.value })} />
              <FieldError error={error} field="name" />
            </label>
            <label>Loại hình
              <select value={domain} onChange={(event) => {
                const nextDomain = event.target.value as BusinessDomain
                setDomain(nextDomain)
                setForm((current) => ({ ...current, categoryId: 0 }))
              }}>
                <option value="BEAUTY">Làm đẹp</option><option value="FOOD_DRINK">Ẩm thực</option>
              </select>
            </label>
            <label>Danh mục
              <select required value={form.categoryId || ''} onChange={(event) => setForm({ ...form, categoryId: Number(event.target.value) || 0 })}>
                <option value="">Chọn danh mục</option>
                {matchingCategories.map((category) => <option key={category.id} value={category.id}>{categoryLabel(category.name)}</option>)}
              </select>
              <FieldError error={error} field="categoryId" />
            </label>
            <label>Số điện thoại
              <input type="tel" maxLength={32} value={form.phoneNumber || ''} onChange={(event) => setForm({ ...form, phoneNumber: event.target.value })} />
              <FieldError error={error} field="phoneNumber" />
            </label>
            <label>Tỉnh/thành
              <input maxLength={120} value={form.provinceName || ''} onChange={(event) => setForm({ ...form, provinceName: event.target.value })} />
              <FieldError error={error} field="provinceName" />
            </label>
            <label>Phường/xã
              <input maxLength={120} value={form.wardName || ''} onChange={(event) => setForm({ ...form, wardName: event.target.value })} />
              <FieldError error={error} field="wardName" />
            </label>
            <label>Vĩ độ
              <input type="number" step="any" min="-90" max="90" value={form.latitude ?? ''} onChange={(event) => setForm({ ...form, latitude: event.target.value === '' ? null : Number(event.target.value) })} />
              <FieldError error={error} field="latitude" />
            </label>
            <label>Kinh độ
              <input type="number" step="any" min="-180" max="180" value={form.longitude ?? ''} onChange={(event) => setForm({ ...form, longitude: event.target.value === '' ? null : Number(event.target.value) })} />
              <FieldError error={error} field="longitude" />
            </label>
            <label>Ảnh đại diện (URL)
              <input type="url" maxLength={2048} value={form.avatarUrl || ''} onChange={(event) => setForm({ ...form, avatarUrl: event.target.value })} />
              <FieldError error={error} field="avatarUrl" />
            </label>
            <label className="full-width">Địa chỉ chi tiết
              <input maxLength={500} value={form.addressDetail || ''} onChange={(event) => setForm({ ...form, addressDetail: event.target.value })} />
              <FieldError error={error} field="addressDetail" />
            </label>
            <label className="full-width">Mô tả
              <textarea maxLength={2000} value={form.description || ''} onChange={(event) => setForm({ ...form, description: event.target.value })} />
              <FieldError error={error} field="description" />
            </label>
          </div>
          <div className="button-row">
            <button className="button button-primary" disabled={busy || categoriesLoading || categories.length === 0}>{busy ? 'Đang lưu...' : 'Lưu thông tin'}</button>
            {business?.status === 'DRAFT' && <button type="button" className="button button-success" disabled={busy} onClick={() => setConfirm('submit')}>Gửi xét duyệt</button>}
            {business?.status === 'APPROVED' && <button type="button" className="button button-light" disabled={busy} onClick={() => setConfirm('active')}>{business.isActive ? 'Tắt hoạt động' : 'Bật hoạt động'}</button>}
          </div>
        </form>
      </Panel>
      {business && <div className="tabs" role="tablist" aria-label="Quản lý danh mục cơ sở">
        {tabs.map((item) => <button key={item.id} className={`tab-button${tab === item.id ? ' active' : ''}`} role="tab" aria-selected={tab === item.id} onClick={() => setTab(item.id)}>{item.label}</button>)}
      </div>}
      {business && tab === 'images-hours' && <ImagesHoursPanel business={business} />}
      {business && tab === 'services-staff' && business.domain === 'BEAUTY' && <BeautyPanel business={business} />}
      {business && tab === 'services-staff' && business.domain === 'FOOD_DRINK' && <p className="muted">Dịch vụ và nhân viên làm đẹp không áp dụng cho cơ sở ẩm thực.</p>}
      {business && tab === 'dining' && business.domain === 'FOOD_DRINK' && <DiningPanel business={business} />}
      {business && tab === 'dining' && business.domain === 'BEAUTY' && <p className="muted">Khu vực và bàn không áp dụng cho cơ sở làm đẹp.</p>}
      <ConfirmDialog
        open={Boolean(confirm)}
        title={confirm === 'submit' ? 'Gửi hồ sơ xét duyệt' : `${business?.isActive ? 'Tắt' : 'Bật'} hoạt động cơ sở`}
        confirmLabel="Xác nhận"
        busy={busy}
        onCancel={() => { if (!busy) setConfirm(null) }}
        onConfirm={() => void runConfirmedAction()}
      >
        <p>{confirm === 'submit'
          ? 'Hồ sơ sẽ được chuyển sang trạng thái chờ duyệt. Bạn vẫn có thể xem thông tin cơ sở.'
          : `Xác nhận ${business?.isActive ? 'tắt' : 'bật'} trạng thái hoạt động của cơ sở?`}</p>
        {Boolean(error) && <ErrorState error={error} />}
      </ConfirmDialog>
    </>
  )
}

function toBusinessRequest(business: Business): BusinessRequest {
  return {
    name: business.name,
    categoryId: business.categoryId,
    description: business.description,
    phoneNumber: business.phoneNumber,
    provinceName: business.provinceName,
    wardName: business.wardName,
    addressDetail: business.addressDetail,
    latitude: business.latitude,
    longitude: business.longitude,
    avatarUrl: business.avatarUrl,
  }
}

function ImagesHoursPanel({ business }: { business: Business }) {
  const [imageUrl, setImageUrl] = useState('')
  const [error, setError] = useState<unknown>(null)
  const [busy, setBusy] = useState(false)
  const [hoursDraft, setHoursDraft] = useState<HourEntry[] | null>(null)
  const imagesLoad = useCallback(() => providerApi.images(business.id), [business.id])
  const hoursLoad = useCallback(() => providerApi.hours(business.id), [business.id])
  const { data: images, loading, error: loadError, reload } = useApiResource(`images:${business.id}`, imagesLoad)
  const {
    data: existingHours,
    loading: hoursLoading,
    error: hoursError,
    reload: reloadHours,
  } = useApiResource(`hours:${business.id}`, hoursLoad)
  const hours = hoursDraft ?? existingHours ?? []

  async function addImage(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await providerApi.addImage(business.id, imageUrl.trim(), (images?.length ?? 0))
      setImageUrl('')
      reload()
    } catch (requestError) {
      setError(requestError)
    } finally {
      setBusy(false)
    }
  }

  async function deleteImage(image: ImageEntry) {
    if (!window.confirm(`Xóa ảnh ${image.imageUrl}?`)) return
    setBusy(true)
    setError(null)
    try {
      await providerApi.deleteImage(business.id, image.id)
      reload()
    } catch (requestError) {
      setError(requestError)
    } finally {
      setBusy(false)
    }
  }

  async function saveHours() {
    setBusy(true)
    setError(null)
    try {
      await providerApi.replaceHours(business.id, hours)
      setHoursDraft(hours)
      reloadHours()
    } catch (requestError) {
      setError(requestError)
    } finally {
      setBusy(false)
    }
  }

  function updateHour(dayOfWeek: number, patch: Partial<HourEntry> | null) {
    setHoursDraft((current) => {
      const currentHours = current ?? existingHours ?? []
      const withoutDay = currentHours.filter((entry) => entry.dayOfWeek !== dayOfWeek)
      return patch ? [...withoutDay, { dayOfWeek, openTime: '09:00', closeTime: '17:00', ...patch }].sort((a, b) => a.dayOfWeek - b.dayOfWeek) : withoutDay
    })
  }

  return (
    <div className="grid grid-2">
      <Panel title="Ảnh cơ sở">
        {loading && !images && <LoadingState />}
        {Boolean(loadError) && <ErrorState error={loadError} onRetry={reload} />}
        {images && (images.length ? <div className="list-stack">{images.map((image) => (
          <div className="list-row" key={image.id}><div><strong>Ảnh #{image.sortOrder + 1}</strong><p>{image.imageUrl}</p></div><button className="button button-danger" disabled={busy} onClick={() => void deleteImage(image)}>Xóa</button></div>
        ))}</div> : <EmptyState>Chưa có ảnh.</EmptyState>)}
        <form className="inline-form" onSubmit={(event) => void addImage(event)}>
          <label>URL ảnh<input type="url" required maxLength={2048} value={imageUrl} onChange={(event) => setImageUrl(event.target.value)} /></label>
          <button className="button button-primary" disabled={busy}>Thêm ảnh</button>
        </form>
      </Panel>
      <Panel title="Giờ mở cửa">
        {hoursLoading && <LoadingState />}
        {Boolean(hoursError) && <ErrorState error={hoursError} onRetry={reloadHours} />}
        <div className="hours-grid">{weekdays.map((day, index) => {
          const entry = hours.find((item) => item.dayOfWeek === index + 1)
          return <div className="hours-row" key={day}>
            <strong>{day}</strong>
            <label><input type="checkbox" checked={Boolean(entry)} onChange={(event) => updateHour(index + 1, event.target.checked ? {} : null)} /> Mở</label>
            <input aria-label={`${day} mở cửa`} type="time" disabled={!entry} value={entry?.openTime || ''} onChange={(event) => updateHour(index + 1, { ...entry, openTime: event.target.value })} />
            <input aria-label={`${day} đóng cửa`} type="time" disabled={!entry} value={entry?.closeTime || ''} onChange={(event) => updateHour(index + 1, { ...entry, closeTime: event.target.value })} />
          </div>
        })}</div>
        <button className="button button-primary" disabled={busy || hoursLoading || Boolean(hoursError)} onClick={() => void saveHours()}>Lưu giờ mở cửa</button>
      </Panel>
      {Boolean(error) && <div className="full-width"><ErrorState error={error} /><ApiErrorDetails error={error} /></div>}
    </div>
  )
}

function BeautyPanel({ business }: { business: Business }) {
  const [error, setError] = useState<unknown>(null)
  const [busy, setBusy] = useState(false)
  const [name, setName] = useState('')
  const [description, setDescription] = useState('')
  const [price, setPrice] = useState('')
  const [duration, setDuration] = useState('60')
  const [serviceImageUrl, setServiceImageUrl] = useState('')
  const [editingServiceId, setEditingServiceId] = useState<number | null>(null)
  const [staffForm, setStaffForm] = useState({ email: '', fullName: '', phoneNumber: '', password: '' })
  const [selectedStaff, setSelectedStaff] = useState<StaffEntry | null>(null)
  const servicesLoad = useCallback(() => providerApi.services(business.id), [business.id])
  const staffLoad = useCallback(() => providerApi.staff(business.id), [business.id])
  const { data: services, loading: servicesLoading, error: servicesError, reload: reloadServices } = useApiResource(`services:${business.id}`, servicesLoad)
  const { data: staff, loading: staffLoading, error: staffError, reload: reloadStaff } = useApiResource(`staff:${business.id}`, staffLoad)
  const staffHoursLoad = useCallback(() => selectedStaff ? providerApi.staffHours(business.id, selectedStaff.id) : Promise.resolve([]), [business.id, selectedStaff])
  const { data: staffHours, reload: reloadStaffHours } = useApiResource(`staff-hours:${business.id}:${selectedStaff?.id ?? 0}`, staffHoursLoad)

  async function addService(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setBusy(true)
    setError(null)
    try {
      const request = {
        name: name.trim(), description: description.trim() || null,
        priceVnd: Number(price), durationMinutes: Number(duration), imageUrl: serviceImageUrl.trim() || null,
      }
      if (editingServiceId) await providerApi.updateService(business.id, editingServiceId, request)
      else await providerApi.createService(business.id, request)
      setName('')
      setDescription('')
      setPrice('')
      setDuration('60')
      setServiceImageUrl('')
      setEditingServiceId(null)
      reloadServices()
    } catch (requestError) {
      setError(requestError)
    } finally {
      setBusy(false)
    }
  }

  async function toggleService(service: ServiceEntry) {
    setBusy(true)
    setError(null)
    try {
      await providerApi.setServiceActive(business.id, service.id, !service.isActive)
      reloadServices()
    } catch (requestError) {
      setError(requestError)
    } finally {
      setBusy(false)
    }
  }

  async function createStaff(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await providerApi.createStaff(business.id, {
        email: staffForm.email.trim(),
        password: staffForm.password,
        fullName: staffForm.fullName.trim(),
        phoneNumber: staffForm.phoneNumber.trim() || null,
      })
      setStaffForm({ email: '', fullName: '', phoneNumber: '', password: '' })
      reloadStaff()
    } catch (requestError) {
      setError(requestError)
    } finally {
      setBusy(false)
    }
  }

  async function toggleStaff(member: StaffEntry) {
    setBusy(true)
    setError(null)
    try {
      await providerApi.setStaffActive(business.id, member.id, !member.isActive)
      reloadStaff()
    } catch (requestError) {
      setError(requestError)
    } finally {
      setBusy(false)
    }
  }

  async function saveStaffServices(member: StaffEntry, event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const formData = new FormData(event.currentTarget)
    const ids = formData.getAll('serviceId').map(Number)
    setBusy(true)
    setError(null)
    try {
      await providerApi.setStaffServices(business.id, member.id, ids)
      reloadStaff()
    } catch (requestError) {
      setError(requestError)
    } finally {
      setBusy(false)
    }
  }

  async function saveStaffHours(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!selectedStaff) return
    const formData = new FormData(event.currentTarget)
    const entries = weekdays.flatMap((_, index) => {
      const day = index + 1
      if (formData.get(`enabled-${day}`) !== 'on') return []
      return [{
        dayOfWeek: day,
        openTime: String(formData.get(`open-${day}`) || '09:00'),
        closeTime: String(formData.get(`close-${day}`) || '17:00'),
      }]
    })
    setBusy(true)
    setError(null)
    try {
      await providerApi.setStaffHours(business.id, selectedStaff.id, entries)
      reloadStaffHours()
    } catch (requestError) {
      setError(requestError)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="grid grid-2">
      <Panel title="Dịch vụ làm đẹp">
        {servicesLoading && !services && <LoadingState />}
        {Boolean(servicesError) && <ErrorState error={servicesError} onRetry={reloadServices} />}
        {services && (services.length ? <div className="list-stack">{services.map((service) => (
          <div className="list-row" key={service.id}>
            <div><strong>{service.name}</strong><p>{service.description || 'Chưa có mô tả'} · {service.priceVnd.toLocaleString('vi-VN')} ₫ · {service.durationMinutes} phút</p></div>
            <div className="button-row">
              <button className="button button-light" disabled={busy} onClick={() => {
                setEditingServiceId(service.id)
                setName(service.name)
                setDescription(service.description || '')
                setPrice(String(service.priceVnd))
                setDuration(String(service.durationMinutes))
                setServiceImageUrl(service.imageUrl || '')
              }}>Sửa</button>
              <button className="button button-light" disabled={busy} onClick={() => void toggleService(service)}>{service.isActive ? 'Tắt' : 'Bật'}</button>
            </div>
          </div>
        ))}</div> : <EmptyState>Chưa có dịch vụ.</EmptyState>)}
        <form className="form-stack" onSubmit={(event) => void addService(event)}>
          <label>Tên dịch vụ<input required maxLength={200} value={name} onChange={(event) => setName(event.target.value)} /></label>
          <label>Mô tả<textarea maxLength={2000} value={description} onChange={(event) => setDescription(event.target.value)} /></label>
          <label>Ảnh dịch vụ (URL)<input type="url" maxLength={2048} value={serviceImageUrl} onChange={(event) => setServiceImageUrl(event.target.value)} /></label>
          <div className="form-grid">
            <label>Giá (VND)<input type="number" min="0" step="1" required value={price} onChange={(event) => setPrice(event.target.value)} /></label>
            <label>Thời lượng (phút)<input type="number" min="1" step="1" required value={duration} onChange={(event) => setDuration(event.target.value)} /></label>
          </div>
          <div className="button-row">
            <button className="button button-primary" disabled={busy}>{editingServiceId ? 'Lưu dịch vụ' : 'Thêm dịch vụ'}</button>
            {editingServiceId && <button type="button" className="button button-light" onClick={() => {
              setEditingServiceId(null)
              setName('')
              setDescription('')
              setPrice('')
              setDuration('60')
              setServiceImageUrl('')
            }}>Hủy sửa</button>}
          </div>
        </form>
      </Panel>
      <Panel title="Nhân viên">
        {staffLoading && !staff && <LoadingState />}
        {Boolean(staffError) && <ErrorState error={staffError} onRetry={reloadStaff} />}
        {staff && (staff.length ? <div className="list-stack">{staff.map((member) => (
          <div className="staff-card" key={member.id}>
            <div className="list-row">
              <div><strong>{member.fullName}</strong><p>{member.email} · {member.phoneNumber || 'Chưa có số điện thoại'} · {member.accountStatus === 'ACTIVE' ? 'Tài khoản hoạt động' : statusLabel(member.accountStatus)}</p></div>
              <div className="button-row">
                <button className="button button-light" disabled={busy} onClick={() => setSelectedStaff(member)}>Giờ làm</button>
                <button className="button button-light" disabled={busy} onClick={() => void toggleStaff(member)}>{member.isActive ? 'Tắt' : 'Bật'}</button>
              </div>
            </div>
            <form className="checkbox-row" onSubmit={(event) => void saveStaffServices(member, event)}>
              {(services ?? []).map((service) => <label key={service.id}>
                <input type="checkbox" name="serviceId" value={service.id} defaultChecked={member.serviceIds.includes(service.id)} />
                {service.name}
              </label>)}
              <button className="button button-light" disabled={busy}>Lưu dịch vụ nhân viên</button>
            </form>
          </div>
        ))}</div> : <EmptyState>Chưa có nhân viên được cấp cho cơ sở này.</EmptyState>)}
        <form className="form-stack" onSubmit={(event) => void createStaff(event)}>
          <strong>Cấp tài khoản nhân viên</strong>
          <label>Họ tên<input required maxLength={120} value={staffForm.fullName} onChange={(event) => setStaffForm({ ...staffForm, fullName: event.target.value })} /></label>
          <label>Email<input type="email" required maxLength={254} value={staffForm.email} onChange={(event) => setStaffForm({ ...staffForm, email: event.target.value })} /></label>
          <label>Mật khẩu tạm thời<input type="password" required minLength={8} value={staffForm.password} onChange={(event) => setStaffForm({ ...staffForm, password: event.target.value })} /></label>
          <label>Điện thoại (không bắt buộc)<input type="tel" maxLength={32} value={staffForm.phoneNumber} onChange={(event) => setStaffForm({ ...staffForm, phoneNumber: event.target.value })} /></label>
          <button className="button button-primary" disabled={busy}>Tạo nhân viên</button>
        </form>
        {selectedStaff && <form className="form-stack subpanel" onSubmit={(event) => void saveStaffHours(event)}>
          <strong>Giờ làm: {selectedStaff.fullName}</strong>
          <StaffHoursForm existing={staffHours ?? []} />
          <div className="button-row"><button className="button button-primary" disabled={busy}>Lưu giờ làm</button><button type="button" className="button button-light" onClick={() => setSelectedStaff(null)}>Đóng</button></div>
        </form>}
      </Panel>
      {Boolean(error) && <div className="full-width"><ErrorState error={error} /><ApiErrorDetails error={error} /></div>}
    </div>
  )
}

function StaffHoursForm({ existing }: { existing: HourEntry[] }) {
  return <div className="hours-grid">{weekdays.map((day, index) => {
    const entry = existing.find((hour) => hour.dayOfWeek === index + 1)
    return <div className="hours-row" key={day}>
      <strong>{day}</strong>
      <label><input type="checkbox" name={`enabled-${index + 1}`} defaultChecked={Boolean(entry)} /> Làm</label>
      <input type="time" name={`open-${index + 1}`} aria-label={`${day} bắt đầu`} defaultValue={entry?.openTime || '09:00'} />
      <input type="time" name={`close-${index + 1}`} aria-label={`${day} kết thúc`} defaultValue={entry?.closeTime || '17:00'} />
    </div>
  })}</div>
}

function DiningPanel({ business }: { business: Business }) {
  const [areaName, setAreaName] = useState('')
  const [areaEditId, setAreaEditId] = useState<number | null>(null)
  const [tableCode, setTableCode] = useState('')
  const [capacity, setCapacity] = useState('2')
  const [areaId, setAreaId] = useState('')
  const [tableEditId, setTableEditId] = useState<number | null>(null)
  const [previewUrl, setPreviewUrl] = useState('')
  const [error, setError] = useState<unknown>(null)
  const [busy, setBusy] = useState(false)
  const areasLoad = useCallback(() => providerApi.diningAreas(business.id), [business.id])
  const tablesLoad = useCallback(() => providerApi.diningTables(business.id), [business.id])
  const previewsLoad = useCallback(() => providerApi.menuPreviews(business.id), [business.id])
  const { data: areas, loading: areasLoading, error: areasError, reload: reloadAreas } = useApiResource(`areas:${business.id}`, areasLoad)
  const { data: tables, loading: tablesLoading, error: tablesError, reload: reloadTables } = useApiResource(`tables:${business.id}`, tablesLoad)
  const { data: previews, loading: previewsLoading, error: previewsError, reload: reloadPreviews } = useApiResource(`menu-previews:${business.id}`, previewsLoad)

  async function addArea(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setBusy(true)
    setError(null)
    try {
      const saved = areaEditId
        ? await providerApi.updateDiningArea(business.id, areaEditId, areaName.trim())
        : await providerApi.createDiningArea(business.id, areaName.trim())
      setAreaName('')
      setAreaEditId(null)
      if (!areaEditId) setAreaId(String(saved.id))
      reloadAreas()
    } catch (requestError) {
      setError(requestError)
    } finally {
      setBusy(false)
    }
  }

  async function addTable(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!areaId) return
    setBusy(true)
    setError(null)
    try {
      const request = { code: tableCode.trim(), diningAreaId: Number(areaId), capacity: Number(capacity) }
      if (tableEditId) await providerApi.updateDiningTable(business.id, tableEditId, request)
      else await providerApi.createDiningTable(business.id, request)
      setTableCode('')
      setCapacity('2')
      setTableEditId(null)
      reloadTables()
    } catch (requestError) {
      setError(requestError)
    } finally {
      setBusy(false)
    }
  }

  async function addPreview(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await providerApi.addMenuPreview(business.id, previewUrl.trim(), previews?.length ?? 0)
      setPreviewUrl('')
      reloadPreviews()
    } catch (requestError) {
      setError(requestError)
    } finally {
      setBusy(false)
    }
  }

  async function deletePreview(image: ImageEntry) {
    if (!window.confirm(`Xóa ảnh xem trước ${image.imageUrl}?`)) return
    setBusy(true)
    setError(null)
    try {
      await providerApi.deleteMenuPreview(business.id, image.id)
      reloadPreviews()
    } catch (requestError) {
      setError(requestError)
    } finally {
      setBusy(false)
    }
  }

  async function toggleArea(area: DiningArea) {
    setBusy(true)
    setError(null)
    try {
      await providerApi.setDiningAreaActive(business.id, area.id, !area.isActive)
      reloadAreas()
    } catch (requestError) {
      setError(requestError)
    } finally {
      setBusy(false)
    }
  }

  async function toggleTable(table: DiningTable) {
    setBusy(true)
    setError(null)
    try {
      await providerApi.setDiningTableActive(business.id, table.id, !table.isActive)
      reloadTables()
    } catch (requestError) {
      setError(requestError)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="grid grid-2">
      <Panel title="Khu vực ăn uống">
        {areasLoading && !areas && <LoadingState />}
        {Boolean(areasError) && <ErrorState error={areasError} onRetry={reloadAreas} />}
        {areas && (areas.length ? <div className="list-stack">{areas.map((area) => <div className="list-row" key={area.id}>
          <strong>{area.name} · {area.isActive ? 'Đang bật' : 'Đang tắt'}</strong>
          <div className="button-row">
            <button className="button button-light" disabled={busy} onClick={() => { setAreaEditId(area.id); setAreaName(area.name) }}>Sửa</button>
            <button className="button button-light" disabled={busy} onClick={() => void toggleArea(area)}>{area.isActive ? 'Tắt' : 'Bật'}</button>
          </div>
        </div>)}</div> : <EmptyState>Chưa có khu vực ăn uống.</EmptyState>)}
        <form className="inline-form" onSubmit={(event) => void addArea(event)}>
          <label>Tên khu vực<input required maxLength={120} value={areaName} onChange={(event) => setAreaName(event.target.value)} /></label>
          <button className="button button-primary" disabled={busy}>{areaEditId ? 'Lưu khu vực' : 'Thêm khu vực'}</button>
          {areaEditId && <button type="button" className="button button-light" onClick={() => { setAreaEditId(null); setAreaName('') }}>Hủy sửa</button>}
        </form>
      </Panel>
      <Panel title="Bàn">
        {tablesLoading && !tables && <LoadingState />}
        {Boolean(tablesError) && <ErrorState error={tablesError} onRetry={reloadTables} />}
        {tables && (tables.length ? <div className="list-stack">{tables.map((table) => <div className="list-row" key={table.id}>
          <div><strong>{table.code}</strong><p>{areas?.find((area) => area.id === table.diningAreaId)?.name || 'Khu vực'} · {table.capacity} khách · {table.isActive ? 'Đang bật' : 'Đang tắt'}</p></div>
          <div className="button-row">
            <button className="button button-light" disabled={busy} onClick={() => {
              setTableEditId(table.id)
              setTableCode(table.code)
              setCapacity(String(table.capacity))
              setAreaId(String(table.diningAreaId))
            }}>Sửa</button>
            <button className="button button-light" disabled={busy} onClick={() => void toggleTable(table)}>{table.isActive ? 'Tắt' : 'Bật'}</button>
          </div>
        </div>)}</div> : <EmptyState>Chưa có bàn.</EmptyState>)}
        <form className="form-stack" onSubmit={(event) => void addTable(event)}>
          <label>Mã bàn<input required maxLength={50} value={tableCode} onChange={(event) => setTableCode(event.target.value)} /></label>
          <label>Khu vực<select required value={areaId} onChange={(event) => setAreaId(event.target.value)}>
            <option value="">Chọn khu vực</option>{(areas ?? []).filter((area) => area.isActive).map((area) => <option key={area.id} value={area.id}>{area.name}</option>)}
          </select></label>
          <label>Sức chứa<input type="number" required min="1" max="100" value={capacity} onChange={(event) => setCapacity(event.target.value)} /></label>
          <div className="button-row">
            <button className="button button-primary" disabled={busy || !areas?.some((area) => area.isActive)}>{tableEditId ? 'Lưu bàn' : 'Thêm bàn'}</button>
            {tableEditId && <button type="button" className="button button-light" onClick={() => { setTableEditId(null); setTableCode(''); setCapacity('2') }}>Hủy sửa</button>}
          </div>
        </form>
      </Panel>
      <Panel title="Ảnh xem trước thực đơn">
        {previewsLoading && !previews && <LoadingState />}
        {Boolean(previewsError) && <ErrorState error={previewsError} onRetry={reloadPreviews} />}
        {previews && (previews.length ? <div className="list-stack">{previews.map((image) => <div className="list-row" key={image.id}>
          <div><strong>Ảnh #{image.sortOrder + 1}</strong><p>{image.imageUrl}</p></div>
          <button className="button button-danger" disabled={busy} onClick={() => void deletePreview(image)}>Xóa</button>
        </div>)}</div> : <EmptyState>Chưa có ảnh xem trước thực đơn.</EmptyState>)}
        <form className="inline-form" onSubmit={(event) => void addPreview(event)}>
          <label>URL ảnh<input type="url" required maxLength={2048} value={previewUrl} onChange={(event) => setPreviewUrl(event.target.value)} /></label>
          <button className="button button-primary" disabled={busy}>Thêm ảnh</button>
        </form>
      </Panel>
      {Boolean(error) && <div className="full-width"><ErrorState error={error} /><ApiErrorDetails error={error} /></div>}
    </div>
  )
}
