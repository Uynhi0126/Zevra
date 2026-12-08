package com.zevra.android.data.local

import com.zevra.android.domain.model.AppNotification
import com.zevra.android.domain.model.Booking
import com.zevra.android.domain.model.BookingService
import com.zevra.android.domain.model.BookingStatus
import com.zevra.android.domain.model.Business
import com.zevra.android.domain.model.BusinessStatus
import com.zevra.android.domain.model.Category
import com.zevra.android.domain.model.City
import com.zevra.android.domain.model.DiningArea
import com.zevra.android.domain.model.DiningAreaType
import com.zevra.android.domain.model.DiningTable
import com.zevra.android.domain.model.DomainType
import com.zevra.android.domain.model.FaqItem
import com.zevra.android.domain.model.Review
import com.zevra.android.domain.model.Service
import com.zevra.android.domain.model.Staff
import com.zevra.android.domain.model.StaffTier
import com.zevra.android.domain.model.StaffWorkingHour
import com.zevra.android.domain.model.User
import com.zevra.android.domain.model.UserRole
import com.zevra.android.domain.model.WorkingHour
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MockDataSource @Inject constructor() {

    val cities: List<City> = listOf(
        City(
            id = 1,
            name = "TP. Hồ Chí Minh",
            code = "HCM",
            countryCode = "VN",
            isActive = true
        ),
        City(
            id = 2,
            name = "Hà Nội",
            code = "HAN",
            countryCode = "VN",
            isActive = true
        ),
        City(
            id = 3,
            name = "Đà Nẵng",
            code = "DAD",
            countryCode = "VN",
            isActive = true
        ),
        City(
            id = 4,
            name = "Nha Trang",
            code = "CXR",
            countryCode = "VN",
            isActive = true
        ),
        City(
            id = 5,
            name = "Cần Thơ",
            code = "VCA",
            countryCode = "VN",
            isActive = false
        ),
        City(
            id = 6,
            name = "Hải Phòng",
            code = "HPH",
            countryCode = "VN",
            isActive = false
        )
    )

    // Official 2 Domains & 8 Main Categories per ZEVRA Business Rules v1.1 Section 2
    val categories: List<Category> = listOf(
        Category(
            id = "cat_hair_salon",
            name = "Cắt tóc & Tạo kiểu",
            domainType = DomainType.BEAUTY_WELLNESS,
            description = "Cắt tạo kiểu độc quyền, nhuộm balayage và phục hồi tóc cao cấp"
        ),
        Category(
            id = "cat_nail",
            name = "Nail & Làm móng",
            domainType = DomainType.BEAUTY_WELLNESS,
            description = "Sơn gel mềm phong cách Nhật Bản, vẽ móng nghệ thuật và chăm sóc móng tay chân"
        ),
        Category(
            id = "cat_spa_skincare",
            name = "Spa & Chăm sóc da",
            domainType = DomainType.BEAUTY_WELLNESS,
            description = "Liệu pháp tinh dầu, gội đầu dưỡng sinh thảo dược, chăm sóc da mặt chuyên sâu"
        ),
        Category(
            id = "cat_makeup",
            name = "Trang điểm",
            domainType = DomainType.BEAUTY_WELLNESS,
            description = "Trang điểm sự kiện, cô dâu và phong cách tự nhiên thanh lịch"
        ),
        Category(
            id = "cat_restaurant",
            name = "Nhà hàng",
            domainType = DomainType.FOOD_DRINK,
            description = "Ẩm thực không gian sân vườn, món Việt hiện đại và không gian thưởng thức cao cấp"
        ),
        Category(
            id = "cat_cafe",
            name = "Cà phê",
            domainType = DomainType.FOOD_DRINK,
            description = "Cà phê thủ công specialty, không gian thưởng thức và làm việc yên tĩnh"
        ),
        Category(
            id = "cat_beverage_tea",
            name = "Trà & Thức uống",
            domainType = DomainType.FOOD_DRINK,
            description = "Quán trà đạo, matcha chuẩn Nhật và thức uống thảo mộc"
        ),
        Category(
            id = "cat_dessert_bakery",
            name = "Bánh & Tráng miệng",
            domainType = DomainType.FOOD_DRINK,
            description = "Tiệm bánh phong cách Pháp, món tráng miệng tạo hình và bánh ngọt tươi"
        )
    )

    val demoAccounts: MutableMap<String, Pair<String, User>> = mutableMapOf(
        "emma.nguyen@zevra.vn" to (
            "Password123" to User(
                id = "user_emma",
                fullName = "Emma Nguyen",
                email = "emma.nguyen@zevra.vn",
                phone = "+84 908 123 456",
                avatarUrl = "https://images.unsplash.com/photo-1544005313-94ddf0286df2?auto=format&fit=crop&w=300&q=80",
                preferredCityId = 1,
                role = UserRole.CUSTOMER,
                isActive = true,
                isLocked = false
            )
        ),
        "minhanh.tran@zevra.vn" to (
            "Password123" to User(
                id = "user_minhanh",
                fullName = "Minh Anh Tran",
                email = "minhanh.tran@zevra.vn",
                phone = "+84 909 765 321",
                avatarUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?auto=format&fit=crop&w=300&q=80",
                preferredCityId = 1,
                role = UserRole.CUSTOMER,
                isActive = true,
                isLocked = false
            )
        ),
        // Accounts retained in mock store for testing BR-ACC-005 (locked/disabled) and BR-AUTH-* (role guard)
        "locked.customer@zevra.vn" to (
            "Password123" to User(
                id = "user_locked",
                fullName = "Locked Demo User",
                email = "locked.customer@zevra.vn",
                phone = "+84 901 000 111",
                avatarUrl = "https://images.unsplash.com/photo-1544005313-94ddf0286df2?auto=format&fit=crop&w=300&q=80",
                preferredCityId = 1,
                role = UserRole.CUSTOMER,
                isActive = true,
                isLocked = true
            )
        ),
        "provider.luna@zevra.vn" to (
            "Password123" to User(
                id = "prov_1",
                fullName = "Luna Partner Owner",
                email = "provider.luna@zevra.vn",
                phone = "+84 902 000 222",
                avatarUrl = "https://images.unsplash.com/photo-1580489944761-15a19d654956?auto=format&fit=crop&w=300&q=80",
                preferredCityId = 1,
                role = UserRole.PROVIDER,
                isActive = true,
                isLocked = false
            )
        )
    )

    private fun standardBeautyHours(): List<WorkingHour> = DayOfWeek.entries.map { day ->
        WorkingHour(
            dayOfWeek = day,
            openTime = LocalTime.of(9, 0),
            closeTime = LocalTime.of(20, 30),
            isClosed = false
        )
    }

    private fun standardDiningHours(open: Int = 10, close: Int = 22): List<WorkingHour> =
        DayOfWeek.entries.map { day ->
            WorkingHour(
                dayOfWeek = day,
                openTime = LocalTime.of(open, 0),
                closeTime = LocalTime.of(close, 0),
                isClosed = false
            )
        }

    private fun staffSchedule(
        staffId: String,
        offDay: DayOfWeek? = null,
        startHour: Int = 9,
        endHour: Int = 20
    ): List<StaffWorkingHour> = DayOfWeek.entries.map { day ->
        StaffWorkingHour(
            staffId = staffId,
            dayOfWeek = day,
            startTime = LocalTime.of(startHour, 0),
            endTime = LocalTime.of(endHour, 0),
            isDayOff = day == offDay
        )
    }

    private fun buildTables(
        areaId: String,
        prefix: String,
        capacities: List<Int>
    ): List<DiningTable> = capacities.mapIndexed { index, cap ->
        DiningTable(
            id = "${areaId}_tbl_${index + 1}",
            diningAreaId = areaId,
            tableLabel = "$prefix-${index + 1}",
            capacity = cap,
            isActive = true
        )
    }

    val businesses: List<Business> = listOf(
        Business(
            id = "biz_luna_hair",
            providerId = "prov_1",
            name = "Luna Hair Studio",
            tagline = "Architectural cuts & botanical gloss care",
            domainType = DomainType.BEAUTY_WELLNESS,
            categoryId = "cat_hair_salon",
            categoryName = "Hair Salon",
            cityId = 1,
            address = "48 Ngô Đức Kế",
            ward = "Phường Bến Nghé",
            district = "Quận 1",
            latitude = 10.7745,
            longitude = 106.7048,
            rating = 4.9,
            reviewCount = 342,
            priceTier = "₫₫₫",
            startingPriceVnd = 350_000L,
            coverImageUrl = "https://images.unsplash.com/photo-1560066984-138dadb4c035?auto=format&fit=crop&w=1000&q=80",
            galleryImages = listOf(
                "https://images.unsplash.com/photo-1560066984-138dadb4c035?auto=format&fit=crop&w=1000&q=80",
                "https://images.unsplash.com/photo-1522337360788-8b13dee7a37e?auto=format&fit=crop&w=1000&q=80",
                "https://images.unsplash.com/photo-1595476108010-b4d1f102b1b1?auto=format&fit=crop&w=1000&q=80"
            ),
            description = "Luna Hair Studio blends tailored Korean-inspired hair architecture with organic Japanese botanical gloss treatments in the heart of District 1.",
            phone = "+84 28 3822 1190",
            features = listOf("Organic Ammonia-Free Color", "Private Styling Suites", "Complimentary Herbal Tea"),
            workingHours = standardBeautyHours(),
            services = listOf(
                Service(
                    id = "svc_luna_cut",
                    businessId = "biz_luna_hair",
                    name = "Signature Designer Cut & Blowdry",
                    description = "Tailored face-framing haircut with scalp massage wash and silk blowout.",
                    durationMinutes = 60,
                    priceVnd = 480_000L,
                    categoryName = "Hair Salon",
                    imageUrl = "https://images.unsplash.com/photo-1562322140-8baeececf3df?auto=format&fit=crop&w=600&q=80",
                    isPopular = true,
                    isActive = true
                ),
                Service(
                    id = "svc_luna_keratin",
                    businessId = "biz_luna_hair",
                    name = "Silk Keratin Gloss Treatment",
                    description = "Deep restorative steam infusion for mirror shine and frizz control.",
                    durationMinutes = 60,
                    priceVnd = 850_000L,
                    categoryName = "Hair Salon",
                    imageUrl = "https://images.unsplash.com/photo-1522337360788-8b13dee7a37e?auto=format&fit=crop&w=600&q=80",
                    isPopular = true,
                    isActive = true
                ),
                Service(
                    id = "svc_luna_balayage",
                    businessId = "biz_luna_hair",
                    name = "Dimensional Balayage Color",
                    description = "Hand-painted sun-kissed tones paired with bond-building protection.",
                    durationMinutes = 120,
                    priceVnd = 2_200_000L,
                    categoryName = "Hair Salon",
                    imageUrl = "https://images.unsplash.com/photo-1595476108010-b4d1f102b1b1?auto=format&fit=crop&w=600&q=80",
                    isPopular = false,
                    isActive = true
                ),
                Service(
                    id = "svc_luna_scalp",
                    businessId = "biz_luna_hair",
                    name = "Detox Scalp Micro-Mist Ritual",
                    description = "Exfoliating scalp therapy with rosemary essential oil and cooling mist.",
                    durationMinutes = 45,
                    priceVnd = 350_000L,
                    categoryName = "Hair Salon",
                    imageUrl = "https://images.unsplash.com/photo-1519823551278-64ac92734fb1?auto=format&fit=crop&w=600&q=80",
                    isPopular = false,
                    isActive = true
                )
            ),
            staff = listOf(
                Staff(
                    id = "stf_anna",
                    businessId = "biz_luna_hair",
                    name = "Anna Nguyen",
                    role = "Creative Art Director",
                    tier = StaffTier.SENIOR,
                    rating = 4.95,
                    reviewCount = 198,
                    experienceYears = 9,
                    avatarUrl = "https://images.unsplash.com/photo-1580489944761-15a19d654956?auto=format&fit=crop&w=300&q=80",
                    bio = "Specialist in bespoke layered cuts and dimensional balayage.",
                    qualifiedServiceIds = listOf("svc_luna_cut", "svc_luna_keratin", "svc_luna_balayage", "svc_luna_scalp"),
                    workingHours = staffSchedule("stf_anna", offDay = DayOfWeek.MONDAY, startHour = 9, endHour = 19),
                    isAvailable = true
                ),
                Staff(
                    id = "stf_linh",
                    businessId = "biz_luna_hair",
                    name = "Linh Tran",
                    role = "Senior Color & Gloss Specialist",
                    tier = StaffTier.SENIOR,
                    rating = 4.9,
                    reviewCount = 142,
                    experienceYears = 6,
                    avatarUrl = "https://images.unsplash.com/photo-1573496359142-b8d87734a5a2?auto=format&fit=crop&w=300&q=80",
                    bio = "Certified Japanese hair colorist focusing on healthy keratin restoration.",
                    qualifiedServiceIds = listOf("svc_luna_cut", "svc_luna_keratin", "svc_luna_balayage"),
                    workingHours = staffSchedule("stf_linh", offDay = DayOfWeek.TUESDAY, startHour = 10, endHour = 20),
                    isAvailable = true
                ),
                Staff(
                    id = "stf_mai",
                    businessId = "biz_luna_hair",
                    name = "Mai Pham",
                    role = "Junior Stylist & Scalp Therapist",
                    tier = StaffTier.JUNIOR,
                    rating = 4.75,
                    reviewCount = 64,
                    experienceYears = 2,
                    avatarUrl = "https://images.unsplash.com/photo-1567532939604-b6b5b0db2604?auto=format&fit=crop&w=300&q=80",
                    bio = "Passionate about effortless daily styling and calming scalp rituals.",
                    qualifiedServiceIds = listOf("svc_luna_cut", "svc_luna_scalp"),
                    workingHours = staffSchedule("stf_mai", offDay = DayOfWeek.WEDNESDAY, startHour = 9, endHour = 18),
                    isAvailable = true
                )
            ),
            status = BusinessStatus.APPROVED,
            isActive = true,
            isPopular = true,
            isRecommended = true
        ),
        Business(
            id = "biz_bloom_spa",
            providerId = "prov_2",
            name = "Bloom Beauty Spa",
            tagline = "Holistic Vietnamese herbal wellness sanctuary",
            domainType = DomainType.BEAUTY_WELLNESS,
            categoryId = "cat_spa_skincare",
            categoryName = "Spa / Skincare",
            cityId = 1,
            address = "112 Xuân Thủy",
            ward = "Phường Thảo Điền",
            district = "TP. Thủ Đức",
            latitude = 10.8038,
            longitude = 106.7336,
            rating = 4.92,
            reviewCount = 285,
            priceTier = "₫₫₫",
            startingPriceVnd = 450_000L,
            coverImageUrl = "https://images.unsplash.com/photo-1544161515-4ab6ce6db874?auto=format&fit=crop&w=1000&q=80",
            galleryImages = listOf(
                "https://images.unsplash.com/photo-1544161515-4ab6ce6db874?auto=format&fit=crop&w=1000&q=80",
                "https://images.unsplash.com/photo-1540555700478-4be289fbecef?auto=format&fit=crop&w=1000&q=80"
            ),
            description = "A serene botanical retreat in Thảo Điền offering warm volcanic stone therapies, aromatic head spas, and lymphatic renewal.",
            phone = "+84 28 3744 8820",
            features = listOf("Private Couple Suites", "Warm Ginger Compress", "Organic Lotus Oils"),
            workingHours = standardBeautyHours(),
            services = listOf(
                Service(
                    id = "svc_bloom_aroma",
                    businessId = "biz_bloom_spa",
                    name = "Lotus Aromatherapy Full Body Massage",
                    description = "60-minute rhythmic acupressure massage with warm lotus & lemongrass oil.",
                    durationMinutes = 60,
                    priceVnd = 650_000L,
                    categoryName = "Spa / Skincare",
                    imageUrl = "https://images.unsplash.com/photo-1544161515-4ab6ce6db874?auto=format&fit=crop&w=600&q=80",
                    isPopular = true,
                    isActive = true
                ),
                Service(
                    id = "svc_bloom_headspa",
                    businessId = "biz_bloom_spa",
                    name = "Herbal Head Spa & Neck Release",
                    description = "Traditional warm herbal hair rinse with tension-melting shoulder massage.",
                    durationMinutes = 45,
                    priceVnd = 450_000L,
                    categoryName = "Spa / Skincare",
                    imageUrl = "https://images.unsplash.com/photo-1519823551278-64ac92734fb1?auto=format&fit=crop&w=600&q=80",
                    isPopular = true,
                    isActive = true
                ),
                Service(
                    id = "svc_bloom_hotstone",
                    businessId = "biz_bloom_spa",
                    name = "Volcanic Hot Stone Deep Recovery",
                    description = "Heated basalt stones ease deep muscular fatigue and restore circulation.",
                    durationMinutes = 90,
                    priceVnd = 950_000L,
                    categoryName = "Spa / Skincare",
                    imageUrl = "https://images.unsplash.com/photo-1540555700478-4be289fbecef?auto=format&fit=crop&w=600&q=80",
                    isPopular = false,
                    isActive = true
                )
            ),
            staff = listOf(
                Staff(
                    id = "stf_bloom_linh",
                    businessId = "biz_bloom_spa",
                    name = "Linh Tran",
                    role = "Lead Holistic Therapist",
                    tier = StaffTier.SENIOR,
                    rating = 4.94,
                    reviewCount = 160,
                    experienceYears = 7,
                    avatarUrl = "https://images.unsplash.com/photo-1573496359142-b8d87734a5a2?auto=format&fit=crop&w=300&q=80",
                    bio = "Master therapist trained in Thai acupressure and hot stone bodywork.",
                    qualifiedServiceIds = listOf("svc_bloom_aroma", "svc_bloom_headspa", "svc_bloom_hotstone"),
                    workingHours = staffSchedule("stf_bloom_linh", offDay = DayOfWeek.THURSDAY, startHour = 9, endHour = 20),
                    isAvailable = true
                ),
                Staff(
                    id = "stf_bloom_mai",
                    businessId = "biz_bloom_spa",
                    name = "Mai Pham",
                    role = "Herbal Spa Therapist",
                    tier = StaffTier.JUNIOR,
                    rating = 4.82,
                    reviewCount = 73,
                    experienceYears = 3,
                    avatarUrl = "https://images.unsplash.com/photo-1567532939604-b6b5b0db2604?auto=format&fit=crop&w=300&q=80",
                    bio = "Specializes in calming herbal head spa and gentle lymphatic rituals.",
                    qualifiedServiceIds = listOf("svc_bloom_aroma", "svc_bloom_headspa"),
                    workingHours = staffSchedule("stf_bloom_mai", offDay = DayOfWeek.MONDAY, startHour = 10, endHour = 19),
                    isAvailable = true
                )
            ),
            status = BusinessStatus.APPROVED,
            isActive = true,
            isPopular = true,
            isRecommended = true
        ),
        Business(
            id = "biz_rose_nail",
            providerId = "prov_3",
            name = "Rose Nail Studio",
            tagline = "Minimalist Japanese gel artistry & hand spa",
            domainType = DomainType.BEAUTY_WELLNESS,
            categoryId = "cat_nail",
            categoryName = "Nail",
            cityId = 1,
            address = "74 Hai Bà Trưng",
            ward = "Phường Bến Nghé",
            district = "Quận 1",
            latitude = 10.7798,
            longitude = 106.7024,
            rating = 4.85,
            reviewCount = 219,
            priceTier = "₫₫",
            startingPriceVnd = 280_000L,
            coverImageUrl = "https://images.unsplash.com/photo-1604654894610-df63bc536371?auto=format&fit=crop&w=1000&q=80",
            galleryImages = listOf(
                "https://images.unsplash.com/photo-1604654894610-df63bc536371?auto=format&fit=crop&w=1000&q=80",
                "https://images.unsplash.com/photo-1632345031435-8727f6897d53?auto=format&fit=crop&w=1000&q=80"
            ),
            description = "Clean, hospital-grade sterilized nail studio featuring breathable Korean & Japanese gel palettes and rose-petal pedicure soaks.",
            phone = "+84 28 3829 5510",
            features = listOf("Medical Autoclave Sterilization", "Japanese Breathable Gel", "Rose Milk Foot Soak"),
            workingHours = standardBeautyHours(),
            services = listOf(
                Service(
                    id = "svc_rose_gel_mani",
                    businessId = "biz_rose_nail",
                    name = "Japanese Soft Gel Manicure",
                    description = "Precision cuticle care, builder base coat, and glossy gel polish.",
                    durationMinutes = 60,
                    priceVnd = 350_000L,
                    categoryName = "Nail",
                    imageUrl = "https://images.unsplash.com/photo-1604654894610-df63bc536371?auto=format&fit=crop&w=600&q=80",
                    isPopular = true,
                    isActive = true
                ),
                Service(
                    id = "svc_rose_spa_pedi",
                    businessId = "biz_rose_nail",
                    name = "Rose Petal Spa Pedicure",
                    description = "Warm sea-salt soak, heel smoothing, mask wrap, and sheer polish.",
                    durationMinutes = 60,
                    priceVnd = 420_000L,
                    categoryName = "Nail",
                    imageUrl = "https://images.unsplash.com/photo-1632345031435-8727f6897d53?auto=format&fit=crop&w=600&q=80",
                    isPopular = true,
                    isActive = true
                ),
                Service(
                    id = "svc_rose_nailart",
                    businessId = "biz_rose_nail",
                    name = "Bespoke Pearl & Chrome Nail Art",
                    description = "Hand-painted floral motifs, glazed pearl shimmer, or subtle French tips.",
                    durationMinutes = 30,
                    priceVnd = 280_000L,
                    categoryName = "Nail",
                    imageUrl = "https://images.unsplash.com/photo-1519014816548-bf5fe059798b?auto=format&fit=crop&w=600&q=80",
                    isPopular = false,
                    isActive = true
                )
            ),
            staff = listOf(
                Staff(
                    id = "stf_rose_anna",
                    businessId = "biz_rose_nail",
                    name = "Anna Nguyen",
                    role = "Master Nail Artist",
                    tier = StaffTier.SENIOR,
                    rating = 4.91,
                    reviewCount = 134,
                    experienceYears = 6,
                    avatarUrl = "https://images.unsplash.com/photo-1580489944761-15a19d654956?auto=format&fit=crop&w=300&q=80",
                    bio = "Known for delicate micro-French lines and durable builder overlays.",
                    qualifiedServiceIds = listOf("svc_rose_gel_mani", "svc_rose_spa_pedi", "svc_rose_nailart"),
                    workingHours = staffSchedule("stf_rose_anna", offDay = DayOfWeek.TUESDAY, startHour = 9, endHour = 19),
                    isAvailable = true
                ),
                Staff(
                    id = "stf_rose_mai",
                    businessId = "biz_rose_nail",
                    name = "Mai Pham",
                    role = "Junior Nail Technician",
                    tier = StaffTier.JUNIOR,
                    rating = 4.78,
                    reviewCount = 52,
                    experienceYears = 2,
                    avatarUrl = "https://images.unsplash.com/photo-1567532939604-b6b5b0db2604?auto=format&fit=crop&w=300&q=80",
                    bio = "Gentle Russian cuticle prep and relaxing spa pedicures.",
                    qualifiedServiceIds = listOf("svc_rose_gel_mani", "svc_rose_spa_pedi"),
                    workingHours = staffSchedule("stf_rose_mai", offDay = DayOfWeek.SUNDAY, startHour = 9, endHour = 18),
                    isAvailable = true
                )
            ),
            status = BusinessStatus.APPROVED,
            isActive = true,
            isPopular = false,
            isRecommended = true
        ),
        Business(
            id = "biz_aura_facial",
            providerId = "prov_2",
            name = "Aura Skin Lounge",
            tagline = "Non-invasive clinical facials & glass-skin glow",
            domainType = DomainType.BEAUTY_WELLNESS,
            categoryId = "cat_spa_skincare",
            categoryName = "Spa / Skincare",
            cityId = 1,
            address = "29A Tú Xương",
            ward = "Phường Võ Thị Sáu",
            district = "Quận 3",
            latitude = 10.7819,
            longitude = 106.6894,
            rating = 4.88,
            reviewCount = 176,
            priceTier = "₫₫₫",
            startingPriceVnd = 590_000L,
            coverImageUrl = "https://images.unsplash.com/photo-1570172619644-dfd03ed5d881?auto=format&fit=crop&w=1000&q=80",
            galleryImages = listOf(
                "https://images.unsplash.com/photo-1570172619644-dfd03ed5d881?auto=format&fit=crop&w=1000&q=80",
                "https://images.unsplash.com/photo-1512290923902-8a9f81dc236c?auto=format&fit=crop&w=1000&q=80"
            ),
            description = "Calm colonial-villa skin clinic in District 3 offering personalized aqua-peel facials, LED phototherapy, and sculpting lymphatic massage.",
            phone = "+84 28 3932 4100",
            features = listOf("3D Skin Diagnostics", "Medical-Grade Serums", "Zero-Downtime Glow"),
            workingHours = standardBeautyHours(),
            services = listOf(
                Service(
                    id = "svc_aura_hydra",
                    businessId = "biz_aura_facial",
                    name = "Hydra-Glow Deep Pore Facial",
                    description = "Gentle vortex cleansing, hyaluronic infusion, and soothing cryo-globe finish.",
                    durationMinutes = 60,
                    priceVnd = 780_000L,
                    categoryName = "Spa / Skincare",
                    imageUrl = "https://images.unsplash.com/photo-1570172619644-dfd03ed5d881?auto=format&fit=crop&w=600&q=80",
                    isPopular = true,
                    isActive = true
                ),
                Service(
                    id = "svc_aura_lift",
                    businessId = "biz_aura_facial",
                    name = "Sculpting Gua Sha & LED Therapy",
                    description = "Buccal & lymphatic facial lifting paired with collagen-boosting red LED.",
                    durationMinutes = 60,
                    priceVnd = 890_000L,
                    categoryName = "Spa / Skincare",
                    imageUrl = "https://images.unsplash.com/photo-1512290923902-8a9f81dc236c?auto=format&fit=crop&w=600&q=80",
                    isPopular = false,
                    isActive = true
                )
            ),
            staff = listOf(
                Staff(
                    id = "stf_aura_linh",
                    businessId = "biz_aura_facial",
                    name = "Linh Tran",
                    role = "Senior Aesthetician",
                    tier = StaffTier.SENIOR,
                    rating = 4.93,
                    reviewCount = 112,
                    experienceYears = 8,
                    avatarUrl = "https://images.unsplash.com/photo-1573496359142-b8d87734a5a2?auto=format&fit=crop&w=300&q=80",
                    bio = "Certified clinical facialist specializing in sensitive barrier repair.",
                    qualifiedServiceIds = listOf("svc_aura_hydra", "svc_aura_lift"),
                    workingHours = staffSchedule("stf_aura_linh", offDay = DayOfWeek.MONDAY, startHour = 9, endHour = 19),
                    isAvailable = true
                )
            ),
            status = BusinessStatus.APPROVED,
            isActive = true,
            isPopular = false,
            isRecommended = true
        ),
        Business(
            id = "biz_velvet_makeup",
            providerId = "prov_3",
            name = "Velvet Atelier Makeup",
            tagline = "Bridal artistry, soft editorial glam & occasion looks",
            domainType = DomainType.BEAUTY_WELLNESS,
            categoryId = "cat_makeup",
            categoryName = "Makeup",
            cityId = 1,
            address = "61 Lý Tự Trọng",
            ward = "Phường Bến Thành",
            district = "Quận 1",
            latitude = 10.7741,
            longitude = 106.6975,
            rating = 4.91,
            reviewCount = 148,
            priceTier = "₫₫₫",
            startingPriceVnd = 650_000L,
            coverImageUrl = "https://images.unsplash.com/photo-1487412947147-5cebf100ffc2?auto=format&fit=crop&w=1000&q=80",
            galleryImages = listOf(
                "https://images.unsplash.com/photo-1487412947147-5cebf100ffc2?auto=format&fit=crop&w=1000&q=80",
                "https://images.unsplash.com/photo-1522335789203-aabd1fc54bc9?auto=format&fit=crop&w=1000&q=80"
            ),
            description = "Intimate natural-light studio specializing in luminous Vietnamese bridal beauty, gala makeup, and quick brow & lip touch-ups.",
            phone = "+84 28 3827 3340",
            features = listOf("Luxury Clean Cosmetics", "Private Bridal Suite", "Studio Ring Lighting"),
            workingHours = standardBeautyHours(),
            services = listOf(
                Service(
                    id = "svc_velvet_event",
                    businessId = "biz_velvet_makeup",
                    name = "Soft Glam Occasion Makeup",
                    description = "Luminous skin prep, tailored eye sculpting, and long-wear satin finish.",
                    durationMinutes = 60,
                    priceVnd = 850_000L,
                    categoryName = "Makeup",
                    imageUrl = "https://images.unsplash.com/photo-1487412947147-5cebf100ffc2?auto=format&fit=crop&w=600&q=80",
                    isPopular = true,
                    isActive = true
                ),
                Service(
                    id = "svc_velvet_touchup",
                    businessId = "biz_velvet_makeup",
                    name = "Express Glow & Brow Sculpt",
                    description = "20-minute refreshing skin touch-up and feathered brow styling.",
                    durationMinutes = 20,
                    priceVnd = 320_000L,
                    categoryName = "Makeup",
                    imageUrl = "https://images.unsplash.com/photo-1522335789203-aabd1fc54bc9?auto=format&fit=crop&w=600&q=80",
                    isPopular = false,
                    isActive = true
                )
            ),
            staff = listOf(
                Staff(
                    id = "stf_velvet_quynh",
                    businessId = "biz_velvet_makeup",
                    name = "Quỳnh Như Võ",
                    role = "Lead Makeup Artist",
                    tier = StaffTier.SENIOR,
                    rating = 4.94,
                    reviewCount = 96,
                    experienceYears = 7,
                    avatarUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?auto=format&fit=crop&w=300&q=80",
                    bio = "Editorial and bridal artist praised for weightless dewy skin finishes.",
                    qualifiedServiceIds = listOf("svc_velvet_event", "svc_velvet_touchup"),
                    workingHours = staffSchedule("stf_velvet_quynh", offDay = DayOfWeek.WEDNESDAY, startHour = 9, endHour = 20),
                    isAvailable = true
                )
            ),
            status = BusinessStatus.APPROVED,
            isActive = true,
            isPopular = true,
            isRecommended = true
        ),
        Business(
            id = "biz_the_garden",
            providerId = "prov_4",
            name = "The Garden Bistro",
            tagline = "Botanical courtyard kitchen & seasonal grill",
            domainType = DomainType.FOOD_DRINK,
            categoryId = "cat_restaurant",
            categoryName = "Restaurant",
            cityId = 1,
            address = "16 Thảo Điền",
            ward = "Phường Thảo Điền",
            district = "TP. Thủ Đức",
            latitude = 10.8051,
            longitude = 106.7314,
            rating = 4.89,
            reviewCount = 412,
            priceTier = "₫₫₫",
            startingPriceVnd = 0L,
            coverImageUrl = "https://images.unsplash.com/photo-1517248135467-4c7edcad34c4?auto=format&fit=crop&w=1000&q=80",
            galleryImages = listOf(
                "https://images.unsplash.com/photo-1517248135467-4c7edcad34c4?auto=format&fit=crop&w=1000&q=80",
                "https://images.unsplash.com/photo-1555396273-367ea4eb4db5?auto=format&fit=crop&w=1000&q=80"
            ),
            menuPreviewImages = listOf(
                "https://images.unsplash.com/photo-1544025162-d76694265947?auto=format&fit=crop&w=900&q=80",
                "https://images.unsplash.com/photo-1559339352-11d035aa65de?auto=format&fit=crop&w=900&q=80"
            ),
            description = "Set within a lush tropical courtyard, The Garden Bistro serves farm-to-table modern Vietnamese plates and wood-fired seafood.",
            phone = "+84 28 3519 2045",
            cuisines = listOf("Modern Vietnamese", "Wood-Fired Grill", "Craft Cocktails"),
            features = listOf("Tropical Courtyard", "Vegetarian Menu", "Evening Acoustic Music"),
            workingHours = standardDiningHours(open = 11, close = 22),
            diningAreas = listOf(
                DiningArea(
                    id = "area_garden_indoor",
                    businessId = "biz_the_garden",
                    type = DiningAreaType.INDOOR,
                    name = "Glasshouse Dining Hall",
                    description = "Air-conditioned botanical conservatory overlooking the courtyard.",
                    maxTableCapacity = 8,
                    totalTables = 6,
                    tables = buildTables("area_garden_indoor", "GH", listOf(2, 2, 4, 4, 6, 8)),
                    isAvailable = true
                ),
                DiningArea(
                    id = "area_garden_outdoor",
                    businessId = "biz_the_garden",
                    type = DiningAreaType.OUTDOOR,
                    name = "Lantern Garden Courtyard",
                    description = "Shaded open-air garden seating beneath frangipani trees.",
                    maxTableCapacity = 6,
                    totalTables = 5,
                    tables = buildTables("area_garden_outdoor", "LG", listOf(2, 2, 4, 4, 6)),
                    isAvailable = true
                ),
                DiningArea(
                    id = "area_garden_terrace",
                    businessId = "biz_the_garden",
                    type = DiningAreaType.TERRACE,
                    name = "Upper Sunset Terrace",
                    description = "Breezy second-floor veranda ideal for sunset cocktails and dinner.",
                    maxTableCapacity = 4,
                    totalTables = 4,
                    tables = buildTables("area_garden_terrace", "ST", listOf(2, 2, 4, 4)),
                    isAvailable = true
                )
            ),
            status = BusinessStatus.APPROVED,
            isActive = true,
            isPopular = true,
            isRecommended = true
        ),
        Business(
            id = "biz_bloom_coffee",
            providerId = "prov_4",
            name = "Bloom Coffee",
            tagline = "Specialty roastery, matcha bar & all-day brunch",
            domainType = DomainType.FOOD_DRINK,
            categoryId = "cat_cafe",
            categoryName = "Cafe",
            cityId = 1,
            address = "35 Lê Lợi",
            ward = "Phường Bến Nghé",
            district = "Quận 1",
            latitude = 10.7736,
            longitude = 106.7009,
            rating = 4.82,
            reviewCount = 528,
            priceTier = "₫₫",
            startingPriceVnd = 0L,
            coverImageUrl = "https://images.unsplash.com/photo-1554118811-1e0d58224f24?auto=format&fit=crop&w=1000&q=80",
            galleryImages = listOf(
                "https://images.unsplash.com/photo-1554118811-1e0d58224f24?auto=format&fit=crop&w=1000&q=80",
                "https://images.unsplash.com/photo-1495474472287-4d71bcdd2085?auto=format&fit=crop&w=1000&q=80"
            ),
            menuPreviewImages = listOf(
                "https://images.unsplash.com/photo-1495474472287-4d71bcdd2085?auto=format&fit=crop&w=900&q=80",
                "https://images.unsplash.com/photo-1509440159596-0249088772ff?auto=format&fit=crop&w=900&q=80"
            ),
            description = "Sunlit specialty cafe and artisan bakery serving single-origin Đà Lạt Arabica pour-overs, ceremonial Uji matcha, and sourdough brunch.",
            phone = "+84 28 3821 9901",
            cuisines = listOf("Specialty Coffee", "Artisan Bakery", "Brunch"),
            features = listOf("Fast Wi-Fi & Power Outlets", "Fresh Viennoiserie", "Pet-Friendly Patio"),
            workingHours = standardDiningHours(open = 7, close = 21),
            diningAreas = listOf(
                DiningArea(
                    id = "area_bloom_indoor",
                    businessId = "biz_bloom_coffee",
                    type = DiningAreaType.INDOOR,
                    name = "Roastery Lounge",
                    description = "Quiet indoor seating with warm timber tables and pour-over bar view.",
                    maxTableCapacity = 6,
                    totalTables = 6,
                    tables = buildTables("area_bloom_indoor", "RL", listOf(2, 2, 4, 4, 4, 6)),
                    isAvailable = true
                ),
                DiningArea(
                    id = "area_bloom_terrace",
                    businessId = "biz_bloom_coffee",
                    type = DiningAreaType.TERRACE,
                    name = "Balcony Terrace",
                    description = "Breezy second-floor terrace overlooking Lê Lợi boulevard.",
                    maxTableCapacity = 4,
                    totalTables = 4,
                    tables = buildTables("area_bloom_terrace", "BT", listOf(2, 2, 4, 4)),
                    isAvailable = true
                )
            ),
            status = BusinessStatus.APPROVED,
            isActive = true,
            isPopular = true,
            isRecommended = false
        ),
        Business(
            id = "biz_luna_dining",
            providerId = "prov_5",
            name = "Luna Dining",
            tagline = "Contemporary tasting menu & skyline cellar",
            domainType = DomainType.FOOD_DRINK,
            categoryId = "cat_restaurant",
            categoryName = "Restaurant",
            cityId = 1,
            address = "Tầng 22, 88 Đồng Khởi",
            ward = "Phường Bến Nghé",
            district = "Quận 1",
            latitude = 10.7763,
            longitude = 106.7037,
            rating = 4.96,
            reviewCount = 264,
            priceTier = "₫₫₫₫",
            startingPriceVnd = 0L,
            coverImageUrl = "https://images.unsplash.com/photo-1414235077428-338989a2e8c0?auto=format&fit=crop&w=1000&q=80",
            galleryImages = listOf(
                "https://images.unsplash.com/photo-1414235077428-338989a2e8c0?auto=format&fit=crop&w=1000&q=80",
                "https://images.unsplash.com/photo-1559339352-11d035aa65de?auto=format&fit=crop&w=1000&q=80"
            ),
            menuPreviewImages = listOf(
                "https://images.unsplash.com/photo-1414235077428-338989a2e8c0?auto=format&fit=crop&w=900&q=80",
                "https://images.unsplash.com/photo-1504674900247-0877df9cc836?auto=format&fit=crop&w=900&q=80"
            ),
            description = "Intimate 7-course Indochina-French tasting experience perched above the Saigon River with curated cellar views.",
            phone = "+84 28 3824 7788",
            cuisines = listOf("Contemporary Tasting", "Indochina-French", "River View"),
            features = listOf("Saigon River Panorama", "Sommelier Cellar", "Smart Elegant Dress Code"),
            workingHours = standardDiningHours(open = 17, close = 23),
            diningAreas = listOf(
                DiningArea(
                    id = "area_luna_indoor",
                    businessId = "biz_luna_dining",
                    type = DiningAreaType.INDOOR,
                    name = "Main Crystal Salon",
                    description = "Velvet banquette dining room with floor-to-ceiling city views.",
                    maxTableCapacity = 6,
                    totalTables = 5,
                    tables = buildTables("area_luna_indoor", "CS", listOf(2, 2, 4, 4, 6)),
                    isAvailable = true
                ),
                DiningArea(
                    id = "area_luna_terrace",
                    businessId = "biz_luna_dining",
                    type = DiningAreaType.TERRACE,
                    name = "Skyline River Terrace",
                    description = "Candlelit open-air terrace overlooking the Saigon River.",
                    maxTableCapacity = 4,
                    totalTables = 4,
                    tables = buildTables("area_luna_terrace", "SR", listOf(2, 2, 4, 4)),
                    isAvailable = true
                )
            ),
            status = BusinessStatus.APPROVED,
            isActive = true,
            isPopular = true,
            isRecommended = true
        ),
        Business(
            id = "biz_lotus_teahouse",
            providerId = "prov_4",
            name = "Trà Thất Liên Hoa",
            tagline = "Ceremonial oolong, lotus tea & quiet courtyard salon",
            domainType = DomainType.FOOD_DRINK,
            categoryId = "cat_beverage_tea",
            categoryName = "Beverage / Tea",
            cityId = 1,
            address = "19 Nguyễn Thị Minh Khai",
            ward = "Phường Bến Nghé",
            district = "Quận 1",
            latitude = 10.7852,
            longitude = 106.7011,
            rating = 4.87,
            reviewCount = 189,
            priceTier = "₫₫",
            startingPriceVnd = 0L,
            coverImageUrl = "https://images.unsplash.com/photo-1558160074-4d7d8bdf4256?auto=format&fit=crop&w=1000&q=80",
            galleryImages = listOf(
                "https://images.unsplash.com/photo-1558160074-4d7d8bdf4256?auto=format&fit=crop&w=1000&q=80",
                "https://images.unsplash.com/photo-1544787219-7f47ccb76574?auto=format&fit=crop&w=1000&q=80"
            ),
            menuPreviewImages = listOf(
                "https://images.unsplash.com/photo-1558160074-4d7d8bdf4256?auto=format&fit=crop&w=900&q=80",
                "https://images.unsplash.com/photo-1563822249548-9a72b6353cd1?auto=format&fit=crop&w=900&q=80"
            ),
            description = "Calm contemporary teahouse pouring West Lake lotus-scented green tea, roasted oolong flights, and cold-brewed botanical infusions.",
            phone = "+84 28 3825 4409",
            cuisines = listOf("Lotus Tea", "Artisanal Oolong", "Matcha & Infusions"),
            features = listOf("Private Tatami Nooks", "Koi Courtyard", "Afternoon Tea Flights"),
            workingHours = standardDiningHours(open = 9, close = 22),
            diningAreas = listOf(
                DiningArea(
                    id = "area_tea_indoor",
                    businessId = "biz_lotus_teahouse",
                    type = DiningAreaType.INDOOR,
                    name = "Zen Tea Salon",
                    description = "Warm cedarwood booths ideal for unhurried tea tastings.",
                    maxTableCapacity = 6,
                    totalTables = 5,
                    tables = buildTables("area_tea_indoor", "ZT", listOf(2, 2, 4, 4, 6)),
                    isAvailable = true
                ),
                DiningArea(
                    id = "area_tea_outdoor",
                    businessId = "biz_lotus_teahouse",
                    type = DiningAreaType.OUTDOOR,
                    name = "Koi Garden Deck",
                    description = "Peaceful shaded pond-side wooden deck.",
                    maxTableCapacity = 4,
                    totalTables = 4,
                    tables = buildTables("area_tea_outdoor", "KD", listOf(2, 2, 4, 4)),
                    isAvailable = true
                )
            ),
            status = BusinessStatus.APPROVED,
            isActive = true,
            isPopular = false,
            isRecommended = true
        ),
        Business(
            id = "biz_maison_patisserie",
            providerId = "prov_5",
            name = "Maison Éclair Patisserie",
            tagline = "French dessert salon, mille-feuille & warm viennoiserie",
            domainType = DomainType.FOOD_DRINK,
            categoryId = "cat_dessert_bakery",
            categoryName = "Dessert / Bakery",
            cityId = 1,
            address = "142 Võ Văn Tần",
            ward = "Phường Võ Thị Sáu",
            district = "Quận 3",
            latitude = 10.7768,
            longitude = 106.6889,
            rating = 4.86,
            reviewCount = 318,
            priceTier = "₫₫",
            startingPriceVnd = 0L,
            coverImageUrl = "https://images.unsplash.com/photo-1509440159596-0249088772ff?auto=format&fit=crop&w=1000&q=80",
            galleryImages = listOf(
                "https://images.unsplash.com/photo-1509440159596-0249088772ff?auto=format&fit=crop&w=1000&q=80",
                "https://images.unsplash.com/photo-1555507036-ab1f4038808a?auto=format&fit=crop&w=1000&q=80"
            ),
            menuPreviewImages = listOf(
                "https://images.unsplash.com/photo-1555507036-ab1f4038808a?auto=format&fit=crop&w=900&q=80",
                "https://images.unsplash.com/photo-1517433670267-08bbd4be890f?auto=format&fit=crop&w=900&q=80"
            ),
            description = "Sunlit patisserie salon in District 3 baking butter croissants, seasonal fruit tarts, and plated afternoon desserts.",
            phone = "+84 28 3930 6622",
            cuisines = listOf("French Patisserie", "Artisan Bakery", "Plated Desserts"),
            features = listOf("Fresh Hourly Bake", "Pastel Salon Seating", "Afternoon Tea Tables"),
            workingHours = standardDiningHours(open = 8, close = 21),
            diningAreas = listOf(
                DiningArea(
                    id = "area_bep_indoor",
                    businessId = "biz_maison_patisserie",
                    type = DiningAreaType.INDOOR,
                    name = "Patisserie Salon",
                    description = "Air-conditioned marble-table salon beside the pastry counter.",
                    maxTableCapacity = 6,
                    totalTables = 6,
                    tables = buildTables("area_bep_indoor", "PS", listOf(2, 2, 4, 4, 4, 6)),
                    isAvailable = true
                ),
                DiningArea(
                    id = "area_bep_outdoor",
                    businessId = "biz_maison_patisserie",
                    type = DiningAreaType.OUTDOOR,
                    name = "Garden Veranda",
                    description = "Breezy courtyard tables shaded by tamarind trees.",
                    maxTableCapacity = 4,
                    totalTables = 4,
                    tables = buildTables("area_bep_outdoor", "GV", listOf(2, 2, 4, 4)),
                    isAvailable = true
                )
            ),
            status = BusinessStatus.APPROVED,
            isActive = true,
            isPopular = true,
            isRecommended = true
        ),
        // Hà Nội (cityId = 2)
        Business(
            id = "biz_hanoi_maison_spa",
            providerId = "prov_2",
            name = "Maison De La Belle Spa",
            tagline = "Heritage Indochina botanical massage & facial suite",
            domainType = DomainType.BEAUTY_WELLNESS,
            categoryId = "cat_spa_skincare",
            categoryName = "Spa / Skincare",
            cityId = 2,
            address = "24 Nhà Chung",
            ward = "Phường Hàng Trống",
            district = "Quận Hoàn Kiếm",
            latitude = 21.0285,
            longitude = 105.8492,
            rating = 4.91,
            reviewCount = 194,
            priceTier = "₫₫₫",
            startingPriceVnd = 520_000L,
            coverImageUrl = "https://images.unsplash.com/photo-1540555700478-4be289fbecef?auto=format&fit=crop&w=1000&q=80",
            galleryImages = listOf(
                "https://images.unsplash.com/photo-1540555700478-4be289fbecef?auto=format&fit=crop&w=1000&q=80",
                "https://images.unsplash.com/photo-1544161515-4ab6ce6db874?auto=format&fit=crop&w=1000&q=80"
            ),
            description = "Quiet colonial townhouse sanctuary steps from St. Joseph's Cathedral offering warm cinnamon-ginger body rituals and jade stone facials.",
            phone = "+84 24 3928 6611",
            features = listOf("Warm Cinnamon Herbal Steam", "Private Suites", "Lotus Tea Ceremony"),
            workingHours = standardBeautyHours(),
            services = listOf(
                Service(
                    id = "svc_hn_heritage_spa",
                    businessId = "biz_hanoi_maison_spa",
                    name = "Indochina Warm Herbal Body Ritual",
                    description = "75-minute signature acupressure and heated herbal poultice therapy.",
                    durationMinutes = 75,
                    priceVnd = 790_000L,
                    categoryName = "Spa / Skincare",
                    imageUrl = "https://images.unsplash.com/photo-1540555700478-4be289fbecef?auto=format&fit=crop&w=600&q=80",
                    isPopular = true,
                    isActive = true
                ),
                Service(
                    id = "svc_hn_jade_facial",
                    businessId = "biz_hanoi_maison_spa",
                    name = "Jade Roller & Hydration Facial",
                    description = "Cooling lymphatic drainage facial for luminous winter hydration.",
                    durationMinutes = 60,
                    priceVnd = 680_000L,
                    categoryName = "Spa / Skincare",
                    imageUrl = "https://images.unsplash.com/photo-1570172619644-dfd03ed5d881?auto=format&fit=crop&w=600&q=80",
                    isPopular = false,
                    isActive = true
                )
            ),
            staff = listOf(
                Staff(
                    id = "stf_hn_ha",
                    businessId = "biz_hanoi_maison_spa",
                    name = "Hà Phương Lê",
                    role = "Senior Holistic Therapist",
                    tier = StaffTier.SENIOR,
                    rating = 4.94,
                    reviewCount = 118,
                    experienceYears = 7,
                    avatarUrl = "https://images.unsplash.com/photo-1573496359142-b8d87734a5a2?auto=format&fit=crop&w=300&q=80",
                    bio = "Specialist in traditional Northern Vietnamese acupressure and herbal poultices.",
                    qualifiedServiceIds = listOf("svc_hn_heritage_spa", "svc_hn_jade_facial"),
                    workingHours = staffSchedule("stf_hn_ha", offDay = DayOfWeek.TUESDAY, startHour = 9, endHour = 19),
                    isAvailable = true
                )
            ),
            status = BusinessStatus.APPROVED,
            isActive = true,
            isPopular = true,
            isRecommended = true
        ),
        Business(
            id = "biz_hanoi_atelier_coffee",
            providerId = "prov_4",
            name = "L'Atelier Old Quarter Cafe",
            tagline = "Egg coffee, slow pour-overs & French courtyard patisserie",
            domainType = DomainType.FOOD_DRINK,
            categoryId = "cat_cafe",
            categoryName = "Cafe",
            cityId = 2,
            address = "18 Điện Biên Phủ",
            ward = "Phường Điện Biên",
            district = "Quận Ba Đình",
            latitude = 21.0319,
            longitude = 105.8407,
            rating = 4.84,
            reviewCount = 310,
            priceTier = "₫₫",
            startingPriceVnd = 0L,
            coverImageUrl = "https://images.unsplash.com/photo-1495474472287-4d71bcdd2085?auto=format&fit=crop&w=1000&q=80",
            galleryImages = listOf(
                "https://images.unsplash.com/photo-1495474472287-4d71bcdd2085?auto=format&fit=crop&w=1000&q=80",
                "https://images.unsplash.com/photo-1554118811-1e0d58224f24?auto=format&fit=crop&w=1000&q=80"
            ),
            menuPreviewImages = listOf(
                "https://images.unsplash.com/photo-1495474472287-4d71bcdd2085?auto=format&fit=crop&w=900&q=80",
                "https://images.unsplash.com/photo-1554118811-1e0d58224f24?auto=format&fit=crop&w=900&q=80"
            ),
            description = "Restored French villa cafe serving velvety Hanoi egg coffee, Sơn La pour-overs, and warm almond croissants.",
            phone = "+84 24 3845 7710",
            cuisines = listOf("Specialty Coffee", "Hanoi Egg Coffee", "Patisserie"),
            features = listOf("Heritage Villa Balcony", "Quiet Reading Room", "All-Day Pastry"),
            workingHours = standardDiningHours(open = 7, close = 22),
            diningAreas = listOf(
                DiningArea(
                    id = "area_hn_indoor",
                    businessId = "biz_hanoi_atelier_coffee",
                    type = DiningAreaType.INDOOR,
                    name = "Villa Library Room",
                    description = "Warm timber indoor lounge overlooking the courtyard trees.",
                    maxTableCapacity = 6,
                    totalTables = 5,
                    tables = buildTables("area_hn_indoor", "VL", listOf(2, 2, 4, 4, 6)),
                    isAvailable = true
                ),
                DiningArea(
                    id = "area_hn_terrace",
                    businessId = "biz_hanoi_atelier_coffee",
                    type = DiningAreaType.TERRACE,
                    name = "Upper Heritage Balcony",
                    description = "Open-air terrace beneath flame-tree branches.",
                    maxTableCapacity = 4,
                    totalTables = 4,
                    tables = buildTables("area_hn_terrace", "HB", listOf(2, 2, 4, 4)),
                    isAvailable = true
                )
            ),
            status = BusinessStatus.APPROVED,
            isActive = true,
            isPopular = true,
            isRecommended = true
        ),
        // Đà Nẵng (cityId = 3)
        Business(
            id = "biz_danang_han_spa",
            providerId = "prov_2",
            name = "Sông Hàn Botanical Spa",
            tagline = "Ocean-breeze aromatherapy & riverside head spa",
            domainType = DomainType.BEAUTY_WELLNESS,
            categoryId = "cat_spa_skincare",
            categoryName = "Spa / Skincare",
            cityId = 3,
            address = "86 Bạch Đằng",
            ward = "Phường Thạch Thang",
            district = "Quận Hải Châu",
            latitude = 16.0718,
            longitude = 108.2245,
            rating = 4.88,
            reviewCount = 158,
            priceTier = "₫₫₫",
            startingPriceVnd = 480_000L,
            coverImageUrl = "https://images.unsplash.com/photo-1519823551278-64ac92734fb1?auto=format&fit=crop&w=1000&q=80",
            galleryImages = listOf(
                "https://images.unsplash.com/photo-1519823551278-64ac92734fb1?auto=format&fit=crop&w=1000&q=80"
            ),
            description = "Bright coastal wellness studio overlooking the Hàn River offering herbal head spa rituals and sun-recovery body treatments.",
            phone = "+84 236 382 4400",
            features = listOf("Riverfront Relaxation Lounge", "Aloe After-Sun Recovery", "Organic Coconut Oils"),
            workingHours = standardBeautyHours(),
            services = listOf(
                Service(
                    id = "svc_dn_headspa",
                    businessId = "biz_danang_han_spa",
                    name = "Coastal Herbal Head Spa & Shoulder Melt",
                    description = "Warm lemongrass hair wash and tension release along neck and shoulders.",
                    durationMinutes = 60,
                    priceVnd = 480_000L,
                    categoryName = "Spa / Skincare",
                    imageUrl = "https://images.unsplash.com/photo-1519823551278-64ac92734fb1?auto=format&fit=crop&w=600&q=80",
                    isPopular = true,
                    isActive = true
                )
            ),
            staff = listOf(
                Staff(
                    id = "stf_dn_vy",
                    businessId = "biz_danang_han_spa",
                    name = "Thảo Vy Nguyễn",
                    role = "Lead Spa Therapist",
                    tier = StaffTier.SENIOR,
                    rating = 4.9,
                    reviewCount = 91,
                    experienceYears = 6,
                    avatarUrl = "https://images.unsplash.com/photo-1580489944761-15a19d654956?auto=format&fit=crop&w=300&q=80",
                    bio = "Focused on restorative post-travel massage and calming head spa techniques.",
                    qualifiedServiceIds = listOf("svc_dn_headspa"),
                    workingHours = staffSchedule("stf_dn_vy", offDay = DayOfWeek.WEDNESDAY, startHour = 9, endHour = 20),
                    isAvailable = true
                )
            ),
            status = BusinessStatus.APPROVED,
            isActive = true,
            isPopular = true,
            isRecommended = true
        ),
        Business(
            id = "biz_danang_mykhe_bistro",
            providerId = "prov_5",
            name = "Mỹ Khê Terrace Bistro",
            tagline = "Coastal seafood grill & sunset veranda",
            domainType = DomainType.FOOD_DRINK,
            categoryId = "cat_restaurant",
            categoryName = "Restaurant",
            cityId = 3,
            address = "102 Võ Nguyên Giáp",
            ward = "Phường Phước Mỹ",
            district = "Quận Sơn Trà",
            latitude = 16.0609,
            longitude = 108.2456,
            rating = 4.86,
            reviewCount = 247,
            priceTier = "₫₫₫",
            startingPriceVnd = 0L,
            coverImageUrl = "https://images.unsplash.com/photo-1559339352-11d035aa65de?auto=format&fit=crop&w=1000&q=80",
            galleryImages = listOf(
                "https://images.unsplash.com/photo-1559339352-11d035aa65de?auto=format&fit=crop&w=1000&q=80"
            ),
            menuPreviewImages = listOf(
                "https://images.unsplash.com/photo-1559339352-11d035aa65de?auto=format&fit=crop&w=900&q=80"
            ),
            description = "Contemporary Central Coast dining room serving fresh line-caught seafood and wood-fired specialties steps from Mỹ Khê beach.",
            phone = "+84 236 393 7788",
            cuisines = listOf("Coastal Seafood", "Central Vietnamese", "Sunset Dining"),
            features = listOf("Ocean Breeze Terrace", "Daily Catch Display", "Sunset Seating"),
            workingHours = standardDiningHours(open = 11, close = 22),
            diningAreas = listOf(
                DiningArea(
                    id = "area_dn_indoor",
                    businessId = "biz_danang_mykhe_bistro",
                    type = DiningAreaType.INDOOR,
                    name = "Coral Dining Room",
                    description = "Air-conditioned coastal dining room with open kitchen view.",
                    maxTableCapacity = 8,
                    totalTables = 5,
                    tables = buildTables("area_dn_indoor", "CD", listOf(2, 4, 4, 6, 8)),
                    isAvailable = true
                ),
                DiningArea(
                    id = "area_dn_terrace",
                    businessId = "biz_danang_mykhe_bistro",
                    type = DiningAreaType.TERRACE,
                    name = "Oceanview Terrace",
                    description = "Open terrace facing Mỹ Khê shoreline.",
                    maxTableCapacity = 6,
                    totalTables = 4,
                    tables = buildTables("area_dn_terrace", "OT", listOf(2, 2, 4, 6)),
                    isAvailable = true
                )
            ),
            status = BusinessStatus.APPROVED,
            isActive = true,
            isPopular = true,
            isRecommended = true
        ),
        // Nha Trang (cityId = 4)
        Business(
            id = "biz_nhatrang_coral_nail",
            providerId = "prov_3",
            name = "Coral Breeze Nail & Spa",
            tagline = "Resort manicure, pearl gel art & cooling foot ritual",
            domainType = DomainType.BEAUTY_WELLNESS,
            categoryId = "cat_nail",
            categoryName = "Nail",
            cityId = 4,
            address = "52 Trần Phú",
            ward = "Phường Lộc Thọ",
            district = "TP. Nha Trang",
            latitude = 12.2388,
            longitude = 109.1967,
            rating = 4.82,
            reviewCount = 115,
            priceTier = "₫₫",
            startingPriceVnd = 290_000L,
            coverImageUrl = "https://images.unsplash.com/photo-1632345031435-8727f6897d53?auto=format&fit=crop&w=1000&q=80",
            galleryImages = listOf(
                "https://images.unsplash.com/photo-1632345031435-8727f6897d53?auto=format&fit=crop&w=1000&q=80"
            ),
            description = "Airy coastal nail studio near Nha Trang beachfront offering pearl gel finishes and mineral sea-salt pedicures.",
            phone = "+84 258 352 1199",
            features = listOf("Sea-Salt Foot Soak", "Breathable Gel", "Walkable Beachfront"),
            workingHours = standardBeautyHours(),
            services = listOf(
                Service(
                    id = "svc_nt_mani",
                    businessId = "biz_nhatrang_coral_nail",
                    name = "Sea-Pearl Soft Gel Manicure",
                    description = "Cuticle care and luminous pearl-sheen gel finish.",
                    durationMinutes = 60,
                    priceVnd = 320_000L,
                    categoryName = "Nail",
                    imageUrl = "https://images.unsplash.com/photo-1632345031435-8727f6897d53?auto=format&fit=crop&w=600&q=80",
                    isPopular = true,
                    isActive = true
                )
            ),
            staff = listOf(
                Staff(
                    id = "stf_nt_ngoc",
                    businessId = "biz_nhatrang_coral_nail",
                    name = "Bảo Ngọc Trần",
                    role = "Senior Nail Artist",
                    tier = StaffTier.SENIOR,
                    rating = 4.87,
                    reviewCount = 74,
                    experienceYears = 5,
                    avatarUrl = "https://images.unsplash.com/photo-1567532939604-b6b5b0db2604?auto=format&fit=crop&w=300&q=80",
                    bio = "Creates coastal pastel nail sets and soothing mineral pedicures.",
                    qualifiedServiceIds = listOf("svc_nt_mani"),
                    workingHours = staffSchedule("stf_nt_ngoc", offDay = DayOfWeek.MONDAY, startHour = 9, endHour = 19),
                    isAvailable = true
                )
            ),
            status = BusinessStatus.APPROVED,
            isActive = true,
            isPopular = true,
            isRecommended = true
        ),
        // Non-public test fixtures verifying BR-BUS-005 / BR-BUS-008 / BR-BUS-014 (excluded from customer discovery)
        Business(
            id = "biz_pending_salon",
            providerId = "prov_1",
            name = "Unapproved Atelier (Pending)",
            tagline = "Awaiting admin approval",
            domainType = DomainType.BEAUTY_WELLNESS,
            categoryId = "cat_hair_salon",
            categoryName = "Hair Salon",
            cityId = 1,
            address = "99 Pasteur",
            ward = "Phường Bến Nghé",
            district = "Quận 1",
            latitude = 10.7780,
            longitude = 106.6990,
            rating = 4.5,
            reviewCount = 0,
            priceTier = "₫₫",
            startingPriceVnd = 250_000L,
            coverImageUrl = "https://images.unsplash.com/photo-1560066984-138dadb4c035?auto=format&fit=crop&w=1000&q=80",
            galleryImages = emptyList(),
            description = "Pending business must not appear in customer discovery.",
            phone = "+84 28 3800 0001",
            workingHours = standardBeautyHours(),
            status = BusinessStatus.PENDING_APPROVAL,
            isActive = true
        ),
        Business(
            id = "biz_suspended_bistro",
            providerId = "prov_4",
            name = "Suspended Courtyard Bistro",
            tagline = "Temporarily suspended venue",
            domainType = DomainType.FOOD_DRINK,
            categoryId = "cat_restaurant",
            categoryName = "Restaurant",
            cityId = 1,
            address = "10 Nguyễn Huệ",
            ward = "Phường Bến Nghé",
            district = "Quận 1",
            latitude = 10.7740,
            longitude = 106.7030,
            rating = 4.4,
            reviewCount = 12,
            priceTier = "₫₫",
            startingPriceVnd = 0L,
            coverImageUrl = "https://images.unsplash.com/photo-1517248135467-4c7edcad34c4?auto=format&fit=crop&w=1000&q=80",
            galleryImages = emptyList(),
            description = "Suspended business must not appear in customer discovery or accept new bookings.",
            phone = "+84 28 3800 0002",
            workingHours = standardDiningHours(),
            status = BusinessStatus.SUSPENDED,
            isActive = false
        )
    )

    val initialBookings: List<Booking>
        get() {
            val now = LocalDateTime.now()
            val today = now.toLocalDate()
            val twoDaysLater = today.plusDays(2)
            val pastDate = today.minusDays(9)
            val cancelledDate = today.minusDays(4)

            // Booking inside the 2-hour cutoff window so users can immediately see
            // the 2-hour policy enforced cleanly, plus a booking 2 days ahead they CAN cancel.
            val soonTime = now.plusMinutes(70).toLocalTime().withSecond(0).withNano(0)
            val soonDate = if (soonTime.isBefore(now.toLocalTime())) today.plusDays(1) else today

            return listOf(
                Booking(
                    id = "bk_101",
                    bookingCode = "ZV-849201",
                    customerId = "user_emma",
                    businessId = "biz_luna_hair",
                    businessName = "Luna Hair Studio",
                    businessImageUrl = "https://images.unsplash.com/photo-1560066984-138dadb4c035?auto=format&fit=crop&w=1000&q=80",
                    businessAddress = "48 Ngô Đức Kế",
                    businessWard = "Phường Bến Nghé",
                    businessDistrict = "Quận 1",
                    businessCityId = 1,
                    businessCityName = "TP. Hồ Chí Minh",
                    businessCategory = "Hair Salon",
                    domainType = DomainType.BEAUTY_WELLNESS,
                    services = listOf(
                        BookingService("svc_luna_cut", "Signature Designer Cut & Blowdry", 60, 480_000L),
                        BookingService("svc_luna_keratin", "Silk Keratin Gloss Treatment", 60, 850_000L)
                    ),
                    staffId = "stf_anna",
                    staffName = "Anna Nguyen",
                    staffRole = "Creative Art Director",
                    staffAvatarUrl = "https://images.unsplash.com/photo-1580489944761-15a19d654956?auto=format&fit=crop&w=300&q=80",
                    date = twoDaysLater,
                    startTime = LocalTime.of(14, 0),
                    endTime = LocalTime.of(16, 0),
                    totalDurationMinutes = 120,
                    totalPriceVnd = 1_330_000L,
                    status = BookingStatus.CONFIRMED,
                    specialRequests = "Please prepare jasmine tea upon arrival.",
                    createdAt = now.minusDays(1)
                ),
                Booking(
                    id = "bk_102",
                    bookingCode = "ZV-849190",
                    customerId = "user_emma",
                    businessId = "biz_the_garden",
                    businessName = "The Garden Bistro",
                    businessImageUrl = "https://images.unsplash.com/photo-1517248135467-4c7edcad34c4?auto=format&fit=crop&w=1000&q=80",
                    businessAddress = "16 Thảo Điền",
                    businessWard = "Phường Thảo Điền",
                    businessDistrict = "TP. Thủ Đức",
                    businessCityId = 1,
                    businessCityName = "TP. Hồ Chí Minh",
                    businessCategory = "Restaurant",
                    domainType = DomainType.FOOD_DRINK,
                    guestCount = 2,
                    diningAreaId = "area_garden_outdoor",
                    diningAreaType = DiningAreaType.OUTDOOR,
                    diningAreaName = "Lantern Garden Courtyard",
                    diningTableId = "area_garden_outdoor_tbl_1",
                    date = soonDate,
                    startTime = soonTime,
                    endTime = soonTime.plusMinutes(90),
                    totalDurationMinutes = 90,
                    totalPriceVnd = 0L,
                    status = BookingStatus.CONFIRMED,
                    specialRequests = "Anniversary dinner table near the lanterns.",
                    createdAt = now.minusDays(2)
                ),
                Booking(
                    id = "bk_103",
                    bookingCode = "ZV-841005",
                    customerId = "user_emma",
                    businessId = "biz_bloom_spa",
                    businessName = "Bloom Beauty Spa",
                    businessImageUrl = "https://images.unsplash.com/photo-1544161515-4ab6ce6db874?auto=format&fit=crop&w=1000&q=80",
                    businessAddress = "112 Xuân Thủy",
                    businessWard = "Phường Thảo Điền",
                    businessDistrict = "TP. Thủ Đức",
                    businessCityId = 1,
                    businessCityName = "TP. Hồ Chí Minh",
                    businessCategory = "Spa / Skincare",
                    domainType = DomainType.BEAUTY_WELLNESS,
                    services = listOf(
                        BookingService("svc_bloom_aroma", "Lotus Aromatherapy Full Body Massage", 60, 650_000L)
                    ),
                    staffId = "stf_bloom_linh",
                    staffName = "Linh Tran",
                    staffRole = "Lead Holistic Therapist",
                    staffAvatarUrl = "https://images.unsplash.com/photo-1573496359142-b8d87734a5a2?auto=format&fit=crop&w=300&q=80",
                    date = pastDate,
                    startTime = LocalTime.of(16, 0),
                    endTime = LocalTime.of(17, 0),
                    totalDurationMinutes = 60,
                    totalPriceVnd = 650_000L,
                    status = BookingStatus.COMPLETED,
                    createdAt = now.minusDays(12)
                ),
                Booking(
                    id = "bk_105",
                    bookingCode = "ZV-840210",
                    customerId = "user_emma",
                    businessId = "biz_rose_nail",
                    businessName = "Rose Nail Studio",
                    businessImageUrl = "https://images.unsplash.com/photo-1604654894610-df63bc536371?auto=format&fit=crop&w=1000&q=80",
                    businessAddress = "74 Hai Bà Trưng",
                    businessWard = "Phường Bến Nghé",
                    businessDistrict = "Quận 1",
                    businessCityId = 1,
                    businessCityName = "TP. Hồ Chí Minh",
                    businessCategory = "Nail",
                    domainType = DomainType.BEAUTY_WELLNESS,
                    services = listOf(
                        BookingService("svc_rose_gel_mani", "Japanese Soft Gel Manicure", 60, 350_000L)
                    ),
                    staffId = "stf_rose_anna",
                    staffName = "Anna Nguyen",
                    staffRole = "Master Nail Artist",
                    staffAvatarUrl = "https://images.unsplash.com/photo-1580489944761-15a19d654956?auto=format&fit=crop&w=300&q=80",
                    date = today.minusDays(6),
                    startTime = LocalTime.of(11, 0),
                    endTime = LocalTime.of(12, 0),
                    totalDurationMinutes = 60,
                    totalPriceVnd = 350_000L,
                    status = BookingStatus.COMPLETED,
                    createdAt = now.minusDays(8)
                ),
                Booking(
                    id = "bk_100_hist",
                    bookingCode = "ZV-836901",
                    customerId = "user_emma",
                    businessId = "biz_luna_hair",
                    businessName = "Luna Hair Studio",
                    businessImageUrl = "https://images.unsplash.com/photo-1560066984-138dadb4c035?auto=format&fit=crop&w=1000&q=80",
                    businessAddress = "48 Ngô Đức Kế",
                    businessWard = "Phường Bến Nghé",
                    businessDistrict = "Quận 1",
                    businessCityId = 1,
                    businessCityName = "TP. Hồ Chí Minh",
                    businessCategory = "Hair Salon",
                    domainType = DomainType.BEAUTY_WELLNESS,
                    services = listOf(
                        BookingService("svc_luna_cut", "Signature Designer Cut & Blowdry", 60, 480_000L)
                    ),
                    staffId = "stf_anna",
                    staffName = "Anna Nguyen",
                    staffRole = "Creative Art Director",
                    staffAvatarUrl = "https://images.unsplash.com/photo-1580489944761-15a19d654956?auto=format&fit=crop&w=300&q=80",
                    date = today.minusDays(15),
                    startTime = LocalTime.of(15, 0),
                    endTime = LocalTime.of(16, 0),
                    totalDurationMinutes = 60,
                    totalPriceVnd = 480_000L,
                    status = BookingStatus.COMPLETED,
                    createdAt = now.minusDays(17)
                ),
                Booking(
                    id = "bk_104",
                    bookingCode = "ZV-839412",
                    customerId = "user_emma",
                    businessId = "biz_bloom_coffee",
                    businessName = "Bloom Coffee",
                    businessImageUrl = "https://images.unsplash.com/photo-1554118811-1e0d58224f24?auto=format&fit=crop&w=1000&q=80",
                    businessAddress = "35 Lê Lợi",
                    businessWard = "Phường Bến Nghé",
                    businessDistrict = "Quận 1",
                    businessCityId = 1,
                    businessCityName = "TP. Hồ Chí Minh",
                    businessCategory = "Cafe",
                    domainType = DomainType.FOOD_DRINK,
                    guestCount = 4,
                    diningAreaId = "area_bloom_terrace",
                    diningAreaType = DiningAreaType.TERRACE,
                    diningAreaName = "Balcony Terrace",
                    diningTableId = "area_bloom_terrace_tbl_3",
                    date = cancelledDate,
                    startTime = LocalTime.of(10, 30),
                    endTime = LocalTime.of(12, 0),
                    totalDurationMinutes = 90,
                    totalPriceVnd = 0L,
                    status = BookingStatus.CANCELLED,
                    createdAt = now.minusDays(6)
                ),
                Booking(
                    id = "bk_106_hist",
                    bookingCode = "ZV-837550",
                    customerId = "user_minhanh",
                    businessId = "biz_the_garden",
                    businessName = "The Garden Bistro",
                    businessImageUrl = "https://images.unsplash.com/photo-1517248135467-4c7edcad34c4?auto=format&fit=crop&w=1000&q=80",
                    businessAddress = "16 Thảo Điền",
                    businessWard = "Phường Thảo Điền",
                    businessDistrict = "TP. Thủ Đức",
                    businessCityId = 1,
                    businessCityName = "TP. Hồ Chí Minh",
                    businessCategory = "Restaurant",
                    domainType = DomainType.FOOD_DRINK,
                    guestCount = 4,
                    diningAreaId = "area_garden_outdoor",
                    diningAreaType = DiningAreaType.OUTDOOR,
                    diningAreaName = "Lantern Garden Courtyard",
                    diningTableId = "area_garden_outdoor_tbl_3",
                    date = today.minusDays(6),
                    startTime = LocalTime.of(19, 0),
                    endTime = LocalTime.of(20, 30),
                    totalDurationMinutes = 90,
                    totalPriceVnd = 0L,
                    status = BookingStatus.COMPLETED,
                    createdAt = now.minusDays(8)
                ),
                Booking(
                    id = "bk_107_hist",
                    bookingCode = "ZV-838210",
                    customerId = "user_minhanh",
                    businessId = "biz_luna_dining",
                    businessName = "Luna Dining",
                    businessImageUrl = "https://images.unsplash.com/photo-1414235077428-338989a2e8c0?auto=format&fit=crop&w=1000&q=80",
                    businessAddress = "Tầng 22, 88 Đồng Khởi",
                    businessWard = "Phường Bến Nghé",
                    businessDistrict = "Quận 1",
                    businessCityId = 1,
                    businessCityName = "TP. Hồ Chí Minh",
                    businessCategory = "Restaurant",
                    domainType = DomainType.FOOD_DRINK,
                    guestCount = 2,
                    diningAreaId = "area_luna_terrace",
                    diningAreaType = DiningAreaType.TERRACE,
                    diningAreaName = "Skyline River Terrace",
                    diningTableId = "area_luna_terrace_tbl_1",
                    date = today.minusDays(4),
                    startTime = LocalTime.of(19, 30),
                    endTime = LocalTime.of(21, 0),
                    totalDurationMinutes = 90,
                    totalPriceVnd = 0L,
                    status = BookingStatus.COMPLETED,
                    createdAt = now.minusDays(6)
                ),
                // Existing slot occupied for Anna Nguyen tomorrow at 10:00-11:00 to demonstrate overlap prevention
                Booking(
                    id = "bk_staff_block_1",
                    bookingCode = "ZV-849999",
                    customerId = "user_minhanh",
                    businessId = "biz_luna_hair",
                    businessName = "Luna Hair Studio",
                    businessImageUrl = "https://images.unsplash.com/photo-1560066984-138dadb4c035?auto=format&fit=crop&w=1000&q=80",
                    businessAddress = "48 Ngô Đức Kế",
                    businessWard = "Phường Bến Nghé",
                    businessDistrict = "Quận 1",
                    businessCityId = 1,
                    businessCityName = "TP. Hồ Chí Minh",
                    businessCategory = "Hair Salon",
                    domainType = DomainType.BEAUTY_WELLNESS,
                    services = listOf(
                        BookingService("svc_luna_cut", "Signature Designer Cut & Blowdry", 60, 480_000L)
                    ),
                    staffId = "stf_anna",
                    staffName = "Anna Nguyen",
                    staffRole = "Creative Art Director",
                    staffAvatarUrl = "https://images.unsplash.com/photo-1580489944761-15a19d654956?auto=format&fit=crop&w=300&q=80",
                    date = today.plusDays(1),
                    startTime = LocalTime.of(10, 0),
                    endTime = LocalTime.of(11, 0),
                    totalDurationMinutes = 60,
                    totalPriceVnd = 480_000L,
                    status = BookingStatus.CONFIRMED,
                    createdAt = now.minusHours(5)
                )
            )
        }

    val initialReviews: List<Review> = listOf(
        Review(
            id = "rev_1",
            bookingId = "bk_100_hist",
            businessId = "biz_luna_hair",
            businessName = "Luna Hair Studio",
            userId = "user_emma",
            userName = "Emma Nguyen",
            userAvatarUrl = "https://images.unsplash.com/photo-1544005313-94ddf0286df2?auto=format&fit=crop&w=300&q=80",
            rating = 5.0,
            comment = "Anna Nguyen gave me the cleanest layered cut I have ever had in Saigon. Calm lavender atmosphere and zero rush.",
            date = LocalDate.now().minusDays(14),
            tag = "Signature Designer Cut"
        ),
        Review(
            id = "rev_2",
            bookingId = "bk_103",
            businessId = "biz_bloom_spa",
            businessName = "Bloom Beauty Spa",
            userId = "user_emma",
            userName = "Emma Nguyen",
            userAvatarUrl = "https://images.unsplash.com/photo-1544005313-94ddf0286df2?auto=format&fit=crop&w=300&q=80",
            rating = 4.9,
            comment = "Linh Tran's lotus aromatherapy massage melted away weeks of neck tension. Loved the warm ginger tea afterward.",
            date = LocalDate.now().minusDays(8),
            tag = "Lotus Aromatherapy"
        ),
        Review(
            id = "rev_3",
            bookingId = "bk_106_hist",
            businessId = "biz_the_garden",
            businessName = "The Garden Bistro",
            userId = "user_minhanh",
            userName = "Minh Anh Tran",
            userAvatarUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?auto=format&fit=crop&w=300&q=80",
            rating = 4.9,
            comment = "The Lantern Garden Courtyard feels magical in the evening. Wood-fired sea bass was unforgettable.",
            date = LocalDate.now().minusDays(5),
            tag = "Outdoor Courtyard"
        ),
        Review(
            id = "rev_4",
            bookingId = "bk_107_hist",
            businessId = "biz_luna_dining",
            businessName = "Luna Dining",
            userId = "user_minhanh",
            userName = "Minh Anh Tran",
            userAvatarUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?auto=format&fit=crop&w=300&q=80",
            rating = 5.0,
            comment = "Impeccable tasting menu atmosphere and sunset river views from the Skyline Terrace.",
            date = LocalDate.now().minusDays(3),
            tag = "Restaurant"
        )
    )

    val initialFavoritesByUser: Map<String, Set<String>> = mapOf(
        "user_emma" to setOf("biz_luna_hair", "biz_the_garden", "biz_bloom_spa"),
        "user_minhanh" to setOf("biz_luna_dining", "biz_rose_nail")
    )

    val initialNotifications: List<AppNotification> = listOf(
        AppNotification(
            id = "notif_1",
            title = "Đặt lịch thành công tại Luna Hair Studio",
            message = "Lịch hẹn của bạn với Anna Nguyen được xếp vào lúc 14:00 sau 2 ngày tới.",
            timestampLabel = "2 giờ trước",
            isUnread = true
        ),
        AppNotification(
            id = "notif_2",
            title = "Nhắc nhở chính sách hủy lịch",
            message = "Lưu ý: Khách hàng có thể hủy lịch trước giờ hẹn tối thiểu 2 tiếng.",
            timestampLabel = "Hôm qua",
            isUnread = true
        ),
        AppNotification(
            id = "notif_3",
            title = "Chào mừng bạn đến với Zevra TP. Hồ Chí Minh",
            message = "Khám phá các salon làm đẹp và nhà hàng nổi bật tại Quận 1, Quận 3 và Thảo Điền.",
            timestampLabel = "3 ngày trước",
            isUnread = false
        )
    )

    val faqItems: List<FaqItem> = listOf(
        FaqItem(
            id = "faq_1",
            category = "Đặt lịch",
            question = "Tôi có thể đặt dịch vụ làm đẹp hoặc đặt bàn trước bao lâu?",
            answer = "Bạn có thể đặt lịch hẹn làm đẹp và đặt bàn ăn 90 phút trước tối đa 30 ngày tùy theo lịch trống của cơ sở và nhân viên."
        ),
        FaqItem(
            id = "faq_2",
            category = "Đặt lịch",
            question = "Tôi có thể đổi giờ hẹn đã đặt không?",
            answer = "Hệ thống Zevra chưa hỗ trợ đổi giờ hẹn. Nếu còn trước giờ hẹn ít nhất 2 tiếng, bạn vui lòng hủy lịch hiện tại và tạo lịch hẹn mới."
        ),
        FaqItem(
            id = "faq_3",
            category = "Hủy lịch",
            question = "Chính sách hủy lịch dành cho khách hàng như thế nào?",
            answer = "Khách hàng có thể hủy lịch miễn phí trước giờ hẹn tối thiểu 2 tiếng. Trong vòng 2 tiếng trước giờ hẹn, tính năng hủy sẽ bị khóa trên ứng dụng—vui lòng liên hệ trực tiếp cơ sở để được hỗ trợ khẩn cấp."
        ),
        FaqItem(
            id = "faq_4",
            category = "Ẩm thực",
            question = "Tại sao tôi không thể chọn số bàn cụ thể khi đặt bàn?",
            answer = "Nhà hàng sẽ tự động sắp xếp bàn phù hợp với số lượng khách tại khu vực bạn đã chọn (Trong nhà, Ngoài trời hoặc Ban công/Sân thượng). Bạn có thể xem trước thực đơn và không cần đặt cọc hay gọi món trước."
        ),
        FaqItem(
            id = "faq_5",
            category = "Tài khoản",
            question = "Thay đổi thành phố ưu tiên có cần cấp quyền vị trí GPS không?",
            answer = "Không. Thành phố ưu tiên được lưu vào cài đặt tài khoản của bạn hoàn toàn độc lập với tọa độ GPS và không bao giờ yêu cầu quyền truy cập vị trí."
        )
    )
}
