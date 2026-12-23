import SwiftUI


// MARK: - Exchange Rate Card
struct ExchangeRateCard: View {
    let rate: ExchangeRate
    let alertSettings: AlertSettings
    @Binding var selectedCurrency: CurrencyType
    @EnvironmentObject var exchangeManager: ExchangeRateManager
    
    var body: some View {
        CardView(cornerRadius: 16, shadowRadius: 8) {
            VStack(spacing: 18) {
                // 헤더
                HStack(alignment: .top) {
                    VStack(alignment: .leading, spacing: 4) {
                        // 통화 선택 드롭다운
                        Menu {
                            ForEach(CurrencyType.allCases, id: \.self) { currency in
                                Button(action: {
                                    DispatchQueue.main.async {
                                        exchangeManager.changeCurrency(to: currency)
                                    }
                                }) {
                                    HStack {
                                        Text("\(currency.symbol)(\(currency.displayName))")
                                            .font(AppTheme.bodyFont)
                                        Spacer()
                                        if selectedCurrency == currency {
                                            Image(systemName: "checkmark")
                                                .foregroundColor(AppTheme.accentText)
                                        }
                                    }
                                    .padding(.vertical, 4)
                                }
                            }
                        } label: {
                            HStack(spacing: 4) {
                                Text("\(rate.curUnit ?? "USD")/KRW")
                                    .font(AppTheme.titleFont)
                                    .foregroundColor(.primary)
                                
                                Image(systemName: "chevron.down")
                                    .font(AppTheme.captionFont)
                                    .foregroundColor(.secondary)
                            }
                        }
                        
                        Text(rate.curNm ?? "대한민국 원")
                            .font(AppTheme.captionFont)
                            .foregroundColor(.secondary)
                    }
                    
                    Spacer()

                    // 마지막 업데이트 시각
                    LastUpdateView()
                        .padding(.top, 6)
                }
                
                // 환율 데이터를 세로로 정렬하여 아름다운 레이아웃 구성
                VStack(spacing: 22) {
                    // 매매기준율 (메인) - 완전 중앙 배치
                    if let dealBasR = rate.dealBasR {
                        let cleanedRate = dealBasR.replacingOccurrences(of: ",", with: "")
                        if let rateValue = Double(cleanedRate) {
                            VStack(spacing: 8) {
                                let rateTitle = exchangeManager.isShowingMarketRate ? "시장 환율" : "매매기준율"
                                Text(CurrencyType(rawValue: rate.curUnit ?? "")?.quoteUnitLabel.map { "\(rateTitle) (\($0))" } ?? rateTitle)
                                    .font(AppTheme.captionFont)
                                    .foregroundColor(.secondary)
                                
                                HStack(alignment: .firstTextBaseline, spacing: 4) {
                                    // 현재 환율 - 폰트 크기 더 키움
                                    Text("\(String(format: "%.2f", rateValue))")
                                        .font(AppTheme.rateFont)
                                        .foregroundColor(ExchangeColorHelper.colorForRate(
                                            rateValue,
                                            threshold: alertSettings.threshold,
                                            thresholdType: alertSettings.thresholdType
                                        ))
                                    
                                    Text("원")
                                        .font(AppTheme.rateUnitFont)
                                        .foregroundColor(ExchangeColorHelper.colorForRate(
                                            rateValue,
                                            threshold: alertSettings.threshold,
                                            thresholdType: alertSettings.thresholdType
                                        ))
                                        .baselineOffset(10) // 텍스트 베이스라인을 위로 이동
                                }
                            }
                            .frame(maxWidth: .infinity) // 전체 너비 사용
                        }
                    }
                    
                    // 전일 대비 변동 (한 줄)
                    Group {
                        if exchangeManager.isDailyChangeLoading {
                            Text("전일 대비 불러오는 중")
                                .foregroundColor(.secondary)
                        } else if let dailyChange = exchangeManager.dailyChanges[selectedCurrency] {
                            HStack(spacing: 6) {
                                Text("전일 대비")
                                    .foregroundColor(.secondary)
                                Text("\(dailyChange.changeValueString) \(dailyChange.changePercentString)")
                                    .fontWeight(.semibold)
                                    .monospacedDigit()
                                    .foregroundColor(dailyChange.isPositive ? AppTheme.rising : AppTheme.falling)
                            }
                        } else {
                            Text("전일 대비 데이터 없음")
                                .foregroundColor(.secondary)
                        }
                    }
                    .font(AppTheme.subheadlineFont)
                    .padding(.top, -8)

                    // TTB/TTS 상세 정보 (서브) - 중앙 정렬
                    ExchangeBuySeelView(rate: rate)
                    .frame(maxWidth: .infinity)
                }
            }
        }
    }
}

// MARK: - Exchange Status Icon
struct ExchangeStatusIcon: View {
    let rate: ExchangeRate
    let alertSettings: AlertSettings
    
    var body: some View {
        if let currentRate = rate.dealBasR, let rateValue = Double(currentRate.replacingOccurrences(of: ",", with: "")) {
            let color = ExchangeColorHelper.colorForRate(
                rateValue,
                threshold: alertSettings.threshold,
                thresholdType: alertSettings.thresholdType
            )
            
            ZStack {
                Circle()
                    .fill(color.opacity(0.1))
                    .frame(width: 50, height: 50)
                
                Image(systemName: iconForRate(rateValue))
                    .font(.title2)
                    .foregroundColor(color)
            }
        }
    }
    
    private func iconForRate(_ rate: Double) -> String {
        switch alertSettings.thresholdType {
        case .upper:
            return rate >= alertSettings.threshold ? "arrow.up.right.circle.fill" : "minus.circle.fill"
        case .lower:
            return rate <= alertSettings.threshold ? "arrow.down.right.circle.fill" : "minus.circle.fill"
        case .both3:
            let upperThreshold = alertSettings.threshold * 1.03  // 기준값의 103%
            let lowerThreshold = alertSettings.threshold * 0.97  // 기준값의 97%
            if rate >= upperThreshold {
                return "arrow.up.right.circle.fill"
            } else if rate <= lowerThreshold {
                return "arrow.down.right.circle.fill"
            } else {
                return "minus.circle.fill"
            }
        case .both:
            let upperThreshold = alertSettings.threshold * 1.05  // 기준값의 105%
            let lowerThreshold = alertSettings.threshold * 0.95  // 기준값의 95%
            if rate >= upperThreshold {
                return "arrow.up.right.circle.fill"
            } else if rate <= lowerThreshold {
                return "arrow.down.right.circle.fill"
            } else {
                return "minus.circle.fill"
            }
        }
    }
}

// MARK: - Alert Settings Card
struct AlertSettingsCard: View {
    let currency: CurrencyType
    @EnvironmentObject var exchangeManager: ExchangeRateManager
    @State private var thresholdText = ""
    @FocusState private var isThresholdFocused: Bool
    
    private var settings: AlertSettings {
        exchangeManager.currencyAlertSettings.settings[currency] ?? AlertSettings.default
    }
    
    private var currentRate: Double? {
        exchangeManager.exchangeRates[currency]?.dealBasR.flatMap(parsePositive)
    }
    
    /// 글자마다 저장하면 입력 중간값(예: 1)이 서버에 기준값으로 올라간다. 입력을 마친 값만 저장한다.
    private func commitThreshold() {
        guard let value = parsePositive(thresholdText) else {
            updateThresholdText()
            return
        }
        guard value != settings.threshold else { return }
        var updatedSettings = settings
        updatedSettings.threshold = value
        exchangeManager.updateAlertSettings(updatedSettings, for: currency)
    }
    
    // thresholdText 초기화
    private func updateThresholdText() {
        if settings.threshold == 0 {
            thresholdText = ""
        } else if settings.threshold.truncatingRemainder(dividingBy: 1) == 0 {
            thresholdText = String(format: "%.0f", settings.threshold)
        } else {
            thresholdText = String(settings.threshold)
        }
    }
    
    var body: some View {
        CardView(cornerRadius: 16, shadowRadius: 8) {
            VStack(spacing: 16) {
                HStack {
                    Image(systemName: "bell.fill")
                        .foregroundColor(AppTheme.primary)
                        .font(AppTheme.headlineFont)
                    
                    VStack(alignment: .leading, spacing: 2) {
                        Text("알림 설정")
                            .font(AppTheme.headlineFont)
                    }
                    
                    Spacer()
                    
                    Toggle("", isOn: Binding(
                        get: { settings.isEnabled },
                        set: { newValue in
                            var updatedSettings = settings
                            updatedSettings.isEnabled = newValue
                            let isFirstSetup = exchangeManager.currencyAlertSettings.settings[currency] == nil
                            if newValue && isFirstSetup,
                               let currentRate {
                                updatedSettings.threshold = AlertSettings.suggestedThreshold(rate: currentRate, type: updatedSettings.thresholdType)
                            }
                            exchangeManager.updateAlertSettings(updatedSettings, for: currency)
                        }
                    ))
                    .toggleStyle(SwitchToggleStyle(tint: AppTheme.primary))
                }
                
                if settings.isEnabled {
                    VStack(spacing: 12) {
                        // 알림 타입 설정
                        VStack(alignment: .leading, spacing: 8) {
                            Text("알림 타입")
                                .font(AppTheme.subheadlineFont)
                            
                            Picker("알림 타입", selection: Binding(
                                get: { settings.thresholdType },
                                set: { newValue in
                                    exchangeManager.updateAlertSettings(settings.changingType(to: newValue, rate: currentRate), for: currency)
                                }
                            )) {
                                ForEach(ThresholdType.allCases, id: \.self) { type in
                                    Text(type.rawValue).tag(type)
                                }
                            }
                            .pickerStyle(.segmented)
                            .font(AppTheme.bodyFont)
                            
                            Text(settings.thresholdType.description)
                                .font(AppTheme.captionFont)
                                .foregroundColor(.secondary)
                        }
                        
                        // 기준값 설정
                        VStack(alignment: .leading, spacing: 8) {
                            Text(currency.quoteUnitLabel.map { "기준값 (원, \($0))" } ?? "기준값 (원)")
                                .font(AppTheme.subheadlineFont)
                            
                            HStack(spacing: 8) {
                                TextField("예: 1350.50", text: $thresholdText)
                                    .focused($isThresholdFocused)
                                    .onChange(of: isThresholdFocused) { _, focused in
                                        if !focused { commitThreshold() }
                                    }
                                    .onSubmit { commitThreshold() }
                                    .onAppear {
                                        updateThresholdText()
                                    }
                                    .onChange(of: settings.threshold) { _, _ in
                                        updateThresholdText()
                                    }
                                    .textFieldStyle(CustomTextFieldStyle())
                                    .keyboardType(.decimalPad)
                                    .font(AppTheme.bodyFont)
                                
                                if isThresholdFocused {
                                    Button(action: {
                                        isThresholdFocused = false
                                    }) {
                                        Text("완료")
                                            .font(AppTheme.subheadlineFont)
                                            .fontWeight(.semibold)
                                            .foregroundColor(AppTheme.onPrimary)
                                            .padding(.horizontal, 12)
                                            .padding(.vertical, 8)
                                            .background(AppTheme.primary)
                                            .cornerRadius(8)
                                    }
                                    .transition(.opacity.combined(with: .scale(scale: 0.85)))
                                } else {
                                    Text("원")
                                        .font(AppTheme.captionFont)
                                        .foregroundColor(.secondary)
                                }
                            }
                            .animation(AnimationHelper.quick, value: isThresholdFocused)
                            
                            if let currentRate, AlertTriggerGate.evaluate(settings: settings, rate: currentRate).met {
                                Text("지금 환율이 이미 기준값에 닿아 있어요. 벗어났다가 다시 닿으면 알려 드려요.")
                                    .font(AppTheme.captionFont)
                                    .foregroundColor(.secondary)
                                    .fixedSize(horizontal: false, vertical: true)
                            }
                        }
                    }
                    .transition(.opacity.combined(with: .move(edge: .top)))
                }
            }
        }
    }
}

// MARK: - Custom Text Field Style
struct CustomTextFieldStyle: TextFieldStyle {
    func _body(configuration: TextField<Self._Label>) -> some View {
        configuration
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
            .background(
                RoundedRectangle(cornerRadius: 12)
                    .fill(Color(.systemGray6))
            )
            .overlay(
                RoundedRectangle(cornerRadius: 12)
                    .stroke(Color(.systemGray4), lineWidth: 0.5)
            )
    }
}

// MARK: - Card View
struct CardView<Content: View>: View {
    let content: Content
    let cornerRadius: CGFloat
    let shadowRadius: CGFloat
    let backgroundColor: Color
    
    init(
        cornerRadius: CGFloat = AppTheme.cardCornerRadius,
        shadowRadius: CGFloat = 8,
        backgroundColor: Color = Color(.secondarySystemBackground),
        @ViewBuilder content: () -> Content
    ) {
        self.cornerRadius = cornerRadius
        self.shadowRadius = shadowRadius
        self.backgroundColor = backgroundColor
        self.content = content()
    }
    
    var body: some View {
        content
            .padding(AppTheme.smallPadding)
            .background(
                RoundedRectangle(cornerRadius: cornerRadius)
                    .fill(backgroundColor)
                    .shadow(
                        color: AppTheme.cardShadow,
                        radius: shadowRadius,
                        x: 0,
                        y: 2
                    )
            )
    }
}

// MARK: - Gradient Button
struct GradientButton: View {
    let title: String
    let icon: String?
    let action: () -> Void
    let isEnabled: Bool
    let gradient: LinearGradient
    
    init(
        title: String,
        icon: String? = nil,
        isEnabled: Bool = true,
        gradient: LinearGradient = AppTheme.primaryGradient,
        action: @escaping () -> Void
    ) {
        self.title = title
        self.icon = icon
        self.isEnabled = isEnabled
        self.gradient = gradient
        self.action = action
    }
    
    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                if let icon = icon {
                    Image(systemName: icon)
                        .font(.title3)
                        .fontWeight(.semibold)
                }
                
                Text(title)
                    .font(AppTheme.headlineFont)
            }
            .foregroundColor(AppTheme.onPrimary)
            .frame(maxWidth: .infinity)
            .frame(height: 56)
            .background(gradient)
            .cornerRadius(AppTheme.cornerRadius)
            .opacity(isEnabled ? 1.0 : 0.6)
        }
        .disabled(!isEnabled)
        .buttonStyle(ScaleButtonStyle())
    }
}

// MARK: - Scale Button Style
struct ScaleButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.95 : 1.0)
            .animation(AnimationHelper.quick, value: configuration.isPressed)
    }
}

// MARK: - Loading View
struct LoadingView: View {
    @State private var isAnimating = false
    
    var body: some View {
        VStack(spacing: 16) {
            ProgressView()
                .scaleEffect(1.5)
                .progressViewStyle(CircularProgressViewStyle(tint: AppTheme.primary))
            
            Text("환율 정보를 가져오는 중...")
                .font(AppTheme.bodyFont)
                .foregroundColor(.secondary)
        }
        .opacity(isAnimating ? 1.0 : 0.8)
        .animation(
            Animation.easeInOut(duration: 1.0)
                .repeatForever(autoreverses: true),
            value: isAnimating
        )
        .onAppear {
            isAnimating = true
        }
    }
}

// MARK: - App Title View
struct AppTitleView: View {
    var title: String = "환율알라미"
    var baseSize: CGFloat = 20
    
    var body: some View {
        HStack(spacing: 8) {
            Image("AppLogo")
                .resizable()
                .scaledToFit()
                .frame(width: baseSize * 1.15, height: baseSize * 1.15)
                .clipShape(RoundedRectangle(cornerRadius: baseSize * 0.27, style: .continuous))
                .accessibilityHidden(true)

            Text(title)
                .font(.system(size: baseSize, weight: .heavy))
                .foregroundColor(AppTheme.primary)
        }
    }
}

// MARK: - Sheet Header (계산기·알림 센터·설정 공용)
struct SheetHeader<Trailing: View>: View {
    let title: String
    let onClose: () -> Void
    @ViewBuilder var trailing: () -> Trailing

    var body: some View {
        VStack(spacing: 0) {
            HStack(spacing: 16) {
                Text(title)
                    .font(.title3.weight(.bold))
                    .foregroundColor(.primary)
                Spacer()
                trailing()
                Button("닫기", action: onClose)
                    .font(AppTheme.bodyFont)
                    .foregroundColor(AppTheme.accentText)
            }
            .padding(.horizontal, 20)
            .padding(.vertical, 14)
            TopSeparator()
        }
    }
}

extension SheetHeader where Trailing == EmptyView {
    init(title: String, onClose: @escaping () -> Void) {
        self.init(title: title, onClose: onClose) { EmptyView() }
    }
}

// MARK: - Gradient Text
struct GradientText: View {
    let text: String
    let font: Font
    let gradient: LinearGradient
    
    var body: some View {
        Text(text)
            .font(font)
            .foregroundColor(.clear)
            .overlay(
                gradient
            )
            .mask(
                Text(text).font(font)
            )
    }
}

// MARK: - Ad Banner Placeholder
struct AdBannerPlaceholder: View {
    @Environment(\.colorScheme) private var colorScheme
    
    var body: some View {
        HStack(spacing: 8) {
            Image(systemName: "rectangle.badge.plus")
                .foregroundColor(.secondary)
            Text("Ad · Banner")
                .font(.footnote)
                .foregroundColor(.secondary)
            Spacer()
        }
        .padding(.horizontal, 12)
        .frame(height: 50)
        .background(
            RoundedRectangle(cornerRadius: 10)
                .fill(Color(UIColor.tertiarySystemFill))
                .overlay(
                    RoundedRectangle(cornerRadius: 10)
                        .stroke(Color(UIColor.separator).opacity(colorScheme == .dark ? 0.6 : 0.3), lineWidth: 0.5)
                )
        )
    }
}

// MARK: - Exchange Buy/Sell View
struct ExchangeBuySeelView: View {
    let rate: ExchangeRate
    @EnvironmentObject var exchangeManager: ExchangeRateManager
    
    var body: some View {
        if let dealBasR = rate.dealBasR {
            let cleanedRate = dealBasR.replacingOccurrences(of: ",", with: "")
            if let baseRate = Double(cleanedRate) {
                VStack(spacing: 8) {
                HStack(spacing: 30) {
                    VStack(spacing: 6) {
                        Text("살때")
                            .font(AppTheme.captionFont)
                            .foregroundColor(.secondary)
                        HStack(alignment: .firstTextBaseline, spacing: 2) {
                            Text(getBuyRate(baseRate: baseRate))
                                .font(AppTheme.headlineFont)
                                .fontWeight(.medium)
                                .foregroundColor(.primary) // 검정색으로 변경
                            Text("원")
                                .font(AppTheme.footnoteFont)
                                .foregroundColor(.secondary)
                        }
                    }
                    
                    Divider()
                        .frame(height: 32)
                        .background(Color(.systemGray4))
                    
                    VStack(spacing: 6) {
                        Text("팔때")
                            .font(AppTheme.captionFont)
                            .foregroundColor(.secondary)
                        HStack(alignment: .firstTextBaseline, spacing: 2) {
                            Text(getSellRate(baseRate: baseRate))
                                .font(AppTheme.headlineFont)
                                .fontWeight(.medium)
                                .foregroundColor(.primary) // 검정색으로 변경
                            Text("원")
                                .font(AppTheme.footnoteFont)
                                .foregroundColor(.secondary)
                        }
                    }
                }
                .frame(maxWidth: .infinity) // 중앙 정렬을 위해 전체 너비 사용
                
                // 은행 고시 현찰가가 아니라 기준 환율에 일률적으로 1.8%를 더하고 뺀 값이다.
                if exchangeManager.isShowingMarketRate {
                    VStack(spacing: 2) {
                        if let currency = CurrencyType(rawValue: rate.curUnit ?? ""),
                           let notice = exchangeManager.noticeValue(for: currency) {
                            Text("오늘 고시 \(String(format: "%.2f", notice))원 (한국수출입은행)")
                                .monospacedDigit()
                        }
                        // 시장 환율 제공처 표기 (이용 약관상 필수)
                        HStack(spacing: 4) {
                            Link(MarketSnapshot.attribution, destination: MarketSnapshot.attributionURL)
                                .underline()
                            Text("· 살때·팔때 ±1.8% 참고값")
                        }
                    }
                    .font(AppTheme.footnoteFont)
                    .foregroundColor(.secondary)
                    .tint(.secondary)
                    .multilineTextAlignment(.center)
                    .frame(maxWidth: .infinity)
                } else {
                    Text("자료: 한국수출입은행 · 살때·팔때는 ±1.8% 참고값")
                        .font(AppTheme.footnoteFont)
                        .foregroundColor(.secondary)
                        .multilineTextAlignment(.center)
                        .frame(maxWidth: .infinity)
                }
                }
            }
        }
    }
    
    private func getBuyRate(baseRate: Double) -> String {
        if let ttb = rate.ttb {
            // API에서 제공된 값 사용
            return ttb
        } else {
            // 고객이 살 때는 기준율보다 비싸다 (데이터와 같은 1.8% 가정)
            return String(format: "%.2f", baseRate * 1.018)
        }
    }
    
    private func getSellRate(baseRate: Double) -> String {
        if let tts = rate.tts {
            // API에서 제공된 값 사용
            return tts
        } else {
            // 고객이 팔 때는 기준율보다 싸다 (데이터와 같은 1.8% 가정)
            return String(format: "%.2f", baseRate * 0.982)
        }
    }
}

// MARK: - Signature View
struct SignatureView: View {
    var body: some View {
        HStack {
            Spacer()
            GradientText(
                text: "by GIROK Labs.",
                font: .system(size: 11, weight: .semibold),
                gradient: AppTheme.exchangeGradient
            )
        }
        .padding(.horizontal, 12)
        .padding(.bottom, 2)
    }
}
